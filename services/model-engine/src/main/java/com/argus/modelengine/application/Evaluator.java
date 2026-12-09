package com.argus.modelengine.application;

import com.argus.modelengine.application.runner.ModelRunner;
import com.argus.modelengine.application.runner.RunnerCounters;
import com.argus.modelengine.domain.marketdata.MarketEvent;
import com.argus.modelengine.domain.marketdata.MarketEventType;
import com.argus.modelengine.domain.model.DeployedInput;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.ModelOutput;
import com.argus.modelengine.domain.model.MutableModelInputs;
import com.argus.modelengine.domain.window.EventWindow;
import com.argus.modelengine.domain.window.Window;
import com.argus.modelengine.domain.window.WindowDefinition;
import com.lmax.disruptor.EventPoller;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.agrona.concurrent.Agent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The evaluator agent (ADR 0029): drains the Disruptor ring, appends each event to the windows of
 * its instrument and kind, runs every model that declared a window that fires, with all its inputs,
 * and hands what each one produces to the {@link PublisherService}.
 *
 * <p>The windows are laid out at startup in one table, indexed by kind of event and then by
 * instrument id, each with the runners of the models that declared it. Deployments that declare the
 * same window on the same instrument share it, so each event is copied once per distinct window.
 * Routing an event is two array lookups and a loop over the windows of its cell. A new kind of
 * event needs a value of {@link MarketEventType} and its windows, not a new table.
 *
 * <p>Runs on its own thread; the windows and the models are used only here, so they need no locks.
 * Allocation-free in steady state.
 */
public final class Evaluator implements Agent {

  private static final Logger LOG = LoggerFactory.getLogger(Evaluator.class);
  // Shared by every cell that no model reads: cells are replaced, never written to
  private static final WindowSubscription<?>[] NO_WINDOWS = new WindowSubscription<?>[0];

  /** Events handled per duty cycle at most, so a burst never holds the thread for too long. */
  static final int BATCH_LIMIT = 256;

  private final EventPoller<MarketDataSlot> poller;
  private final RingOverflowMechanism ringOverflowMechanism;
  // [event type index][instrument id]: the windows that take those events, with their runners
  private final WindowSubscription<?>[][][] windows;
  private final PublisherService publisherService;
  // Created once: a method reference made at each poll would allocate
  private final EventPoller.Handler<MarketDataSlot> eventHandler = this::onEventHandler;

  private int handled = 0;

  /**
   * Creates the windows the deployed models declare, one per distinct window and instrument, and
   * the runner of every deployed model. Startup only.
   *
   * @param poller drains the ring the reader publishes to; created once, gating the ring
   * @param ringOverflowMechanism what the ring does when full, which may ask the evaluator to skip
   *     its backlog
   * @param instruments how many instruments the engine handles, which number them from 0
   * @param models every deployed model the engine runs, each with an id of its own
   * @param publisherService where what the models produce is published; every deployment is
   *     registered with it here
   * @param runnerCounters where the runners count failed evaluations
   * @throws IllegalArgumentException if two deployments share an id, a model reads an instrument
   *     outside that range, or a deployment is given twice
   */
  public Evaluator(
      EventPoller<MarketDataSlot> poller,
      RingOverflowMechanism ringOverflowMechanism,
      int instruments,
      List<DeployedModel> models,
      PublisherService publisherService,
      RunnerCounters runnerCounters) {
    this.poller = poller;
    this.ringOverflowMechanism = ringOverflowMechanism;
    this.publisherService = publisherService;
    checkUniqueIds(models);
    this.windows = windowsOfDeployedModels(models, instruments, runnerCounters);
    for (DeployedModel deployed : models) {
      publisherService.register(deployed);
    }
    LOG.info("Evaluating {} deployed models, with {} windows", models.size(), windowCount(windows));
  }

  /**
   * Skips the backlog if the ring overflowed and the strategy drops the oldest events, logs what
   * the ring lost, then handles up to {@link #BATCH_LIMIT} events.
   *
   * @return the number of events handled
   * @throws Exception if the poller fails
   */
  @Override
  public int doWork() throws Exception {
    handled = 0;
    // Between two polls this thread reads no slot, so it can move its own sequence safely
    ringOverflowMechanism.skipIfRequested(poller.getSequence());
    ringOverflowMechanism.logLosses();
    poller.poll(eventHandler);
    return handled;
  }

  @Override
  public String roleName() {
    return "evaluator";
  }

  /**
   * Handles one slot of the ring: appends its event to every window of its instrument and kind and,
   * for each one that fires, updates the inputs of the models that declared it and runs them, in
   * the order they were deployed, publishing what each one produces before running the next.
   * Evaluator thread. Allocation-free.
   *
   * @param slot the slot, valid only during this call
   * @param sequence its position in the ring
   * @param endOfBatch whether it is the last published one
   * @return {@code true} to go on with the next slot, {@code false} once the batch limit is reached
   */
  private boolean onEventHandler(MarketDataSlot slot, long sequence, boolean endOfBatch) {
    MarketEvent event = slot.event();
    for (WindowSubscription<?> subscription : windows[slot.kind().index()][event.instrumentId()]) {
      Window<?> fired = subscription.append(event);
      if (fired != null) {
        List<ModelRunner<?>> runners = subscription.runners();
        // By index: a for-each would allocate an iterator
        for (int i = 0; i < runners.size(); i++) {
          ModelRunner<?> runner = runners.get(i);
          runner.update(fired, event);
          // Never throws: the runner counts and logs a failing model itself, and returns null
          ModelOutput output = runner.evaluate();
          // Published before the next runner: each output is reused at its next evaluation
          if (output != null && output.hasValue()) {
            publisherService.publish(output);
          }
        }
      }
    }
    handled++;
    return handled < BATCH_LIMIT;
  }

  /**
   * Builds the table of windows: for every input of every deployed model, the window its cell
   * already has with the same definition, or a new one at the end of the cell. Then the model's
   * runner, with the views of its windows, joins the runners of each. Cells and runners keep the
   * order the models were deployed in. Startup only.
   *
   * @param deployedModels every deployed model
   * @param instruments how many instruments the engine handles
   * @param runnerCounters where failed evaluations are counted
   * @return the table, indexed by kind of event and then by instrument id
   * @throws IllegalArgumentException if an input reads an instrument the engine does not handle
   */
  private static WindowSubscription<?>[][][] windowsOfDeployedModels(
      List<DeployedModel> deployedModels, int instruments, RunnerCounters runnerCounters) {
    WindowSubscription<?>[][][] table = emptyTable(instruments);
    for (DeployedModel deployed : deployedModels) {
      List<DeployedInput> inputs = deployed.inputs();
      WindowSubscription<?>[] used = new WindowSubscription<?>[inputs.size()];
      String[] names = new String[inputs.size()];
      Window<?>[] views = new Window<?>[inputs.size()];
      for (int i = 0; i < inputs.size(); i++) {
        DeployedInput input = inputs.get(i);
        if (input.instrumentId() >= instruments) {
          throw new IllegalArgumentException(
              "input '" + input.name() + "' reads an instrument the engine does not handle");
        }
        int type = input.eventType().index();
        int id = input.instrumentId();
        WindowDefinition definition = input.definition().window();
        WindowSubscription<?> existing = find(table[type][id], definition);
        if (existing == null) {
          used[i] = WindowSubscription.of(EventWindow.of(input.eventType(), definition));
          table[type][id] = withWindow(table[type][id], used[i]);
        } else {
          used[i] = existing;
        }
        names[i] = input.name();
        views[i] = used[i].window().view();
      }
      ModelRunner<?> runner =
          ModelRunner.of(deployed, new MutableModelInputs(names, views), runnerCounters);
      // Once per window: a deployment never declares the same window twice (DeployedModel)
      for (WindowSubscription<?> subscription : used) {
        subscription.runners().add(runner);
      }
    }
    return table;
  }

  /**
   * Checks that every deployment has an id of its own: outputs and the deployments topic are keyed
   * by it (ADR 0016). Startup only.
   *
   * @param deployedModels every deployed model
   * @throws IllegalArgumentException if two share an id, whatever their revisions
   */
  private static void checkUniqueIds(List<DeployedModel> deployedModels) {
    Set<Long> ids = new HashSet<>();
    for (DeployedModel deployed : deployedModels) {
      if (!ids.add(deployed.id().id())) {
        throw new IllegalArgumentException(
            "deployment " + deployed.id().id() + " is configured twice");
      }
    }
  }

  /**
   * Creates the table of windows with no window in any cell. Startup only.
   *
   * @param instruments how many instruments the engine handles
   * @return the table, indexed by kind of event and then by instrument id
   */
  private static WindowSubscription<?>[][][] emptyTable(int instruments) {
    WindowSubscription<?>[][][] table =
        new WindowSubscription<?>[MarketEventType.COUNT][instruments][];
    for (WindowSubscription<?>[][] byInstrument : table) {
      Arrays.fill(byInstrument, NO_WINDOWS);
    }
    return table;
  }

  /**
   * The window of a cell with a definition, if a deployment already declared it. A linear scan:
   * startup only, over the few windows of one instrument and kind.
   *
   * @param cell the windows of one instrument and kind of event
   * @param definition the window a deployment declares
   * @return the window with that definition, or {@code null} if the cell has none
   */
  private static @Nullable WindowSubscription<?> find(
      WindowSubscription<?>[] cell, WindowDefinition definition) {
    for (WindowSubscription<?> subscription : cell) {
      if (subscription.window().definition().equals(definition)) {
        return subscription;
      }
    }
    return null;
  }

  /**
   * A cell with one more window at its end. The cell given is left as it is: the copy replaces it
   * in the table. Startup only, where copying a few entries costs nothing.
   *
   * @param cell the windows of one instrument and kind of event
   * @param subscription the window to add
   * @return a new cell, with the same windows followed by the new one
   */
  private static WindowSubscription<?>[] withWindow(
      WindowSubscription<?>[] cell, WindowSubscription<?> subscription) {
    WindowSubscription<?>[] grown = Arrays.copyOf(cell, cell.length + 1);
    grown[cell.length] = subscription;
    return grown;
  }

  /**
   * How many windows the table holds, for the log. Startup only.
   *
   * @param table the table of windows
   * @return the number of distinct windows
   */
  private static int windowCount(WindowSubscription<?>[][][] table) {
    int count = 0;
    for (WindowSubscription<?>[][] byInstrument : table) {
      for (WindowSubscription<?>[] cell : byInstrument) {
        count += cell.length;
      }
    }
    return count;
  }

  /**
   * A window of one instrument and kind of event, with the runners of the models that declared it:
   * what the evaluator appends to, and which models to run when it fires. Generic, so one table
   * holds every kind of event.
   *
   * @param window the window
   * @param runners the runners of the deployments that declared it, in the order they were
   *     deployed. Mutable only while the table is built: nothing else holds the list
   * @param <E> the kind of event the window takes
   */
  private record WindowSubscription<E extends MarketEvent>(
      EventWindow<E> window, List<ModelRunner<?>> runners) {

    /**
     * Creates the subscription of a new window, with no runner yet, for a window whose kind of
     * event is only known at runtime. Startup only.
     *
     * @param window the window
     * @param <E> the kind of event the window takes
     * @return the subscription
     */
    static <E extends MarketEvent> WindowSubscription<E> of(EventWindow<E> window) {
      return new WindowSubscription<>(window, new ArrayList<>());
    }

    /**
     * Appends an event to the window. Allocation-free.
     *
     * @param event an event of the window's kind, valid only during this call
     * @return the window's view if it fires, {@code null} otherwise
     */
    @SuppressWarnings("unchecked") // The table is indexed by the window's own kind of event
    @Nullable Window<E> append(MarketEvent event) {
      return window.append((E) event);
    }
  }
}
