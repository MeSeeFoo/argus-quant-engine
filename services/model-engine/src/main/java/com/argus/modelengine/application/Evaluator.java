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
 * its instrument and kind, then runs every model that declared a window that fired, with all its
 * inputs, and hands what each one produces to the {@link PublisherService}.
 *
 * <p>The windows are laid out at startup in one table, indexed by kind of event and then by
 * instrument id, each cell with the models that read its windows. Deployments that declare the same
 * window on the same instrument share it, so each event is copied once per distinct window (ADR
 * 0034). Routing an event is two array lookups, a loop over the windows of its cell and another
 * over the models that read them. A new kind of event needs a value of {@link MarketEventType} and
 * its windows, not a new table.
 *
 * <p>Runs on its own thread; the windows and the models are used only here, so they need no locks.
 * Allocation-free in steady state.
 */
public final class Evaluator implements Agent {

  private static final Logger LOG = LoggerFactory.getLogger(Evaluator.class);

  /** Events handled per duty cycle at most, so a burst never holds the thread for too long. */
  static final int BATCH_LIMIT = 256;

  private final EventPoller<MarketDataSlot> poller;
  private final RingOverflowMechanism ringOverflowMechanism;
  // [event type index][instrument id]: the windows that take those events, and who reads them
  private final Cell[][] cells;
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
    this.cells = cellsOfDeployedModels(models, instruments, runnerCounters);
    for (DeployedModel deployed : models) {
      publisherService.register(deployed);
    }
    LOG.info("Evaluating {} deployed models, with {} windows", models.size(), windowCount(cells));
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
   * Handles one slot of the ring: appends its event to every window of its instrument and kind, and
   * only then runs the models whose windows fired, once per window, in the order they were deployed
   * and each one's windows in the order it declared them. So what a model sees and produces never
   * depends on the other deployments. What each one produces is published before running the next.
   * Evaluator thread. Allocation-free.
   *
   * @param slot the slot, valid only during this call
   * @param sequence its position in the ring
   * @param endOfBatch whether it is the last published one
   * @return {@code true} to go on with the next slot, {@code false} once the batch limit is reached
   */
  private boolean onEventHandler(MarketDataSlot slot, long sequence, boolean endOfBatch) {
    MarketEvent event = slot.event();
    Cell cell = cells[slot.kind().index()][event.instrumentId()];
    // Every window first: a model reads all its windows, not only the one that fired
    cell.append(event);
    List<Subscription> subscriptions = cell.subscriptions();
    // By index: a for-each would allocate an iterator
    for (int i = 0; i < subscriptions.size(); i++) {
      Subscription subscription = subscriptions.get(i);
      Window<?> fired = subscription.window().fired;
      if (fired != null) {
        runAndPublish(subscription.runner(), fired, event);
      }
    }
    handled++;
    return handled < BATCH_LIMIT;
  }

  /**
   * Runs one model on a window that fired, and publishes what it produces. Evaluator thread.
   * Allocation-free.
   *
   * @param runner the model's runner
   * @param fired the view of the window that fired
   * @param event the event that made it fire, valid only during this call
   */
  private void runAndPublish(ModelRunner<?> runner, Window<?> fired, MarketEvent event) {
    runner.update(fired, event);
    // Never throws: the runner counts and logs a failing model itself, and returns null
    ModelOutput output = runner.evaluate();
    // Published before the next evaluation, which reuses the output
    if (output != null && output.hasValue()) {
      publisherService.publish(output);
    }
  }

  /**
   * Builds the table of cells: for every input of every deployed model, the window its cell already
   * has with the same definition, or a new one. Then the model's runner, with the views of its
   * windows, subscribes to each. Subscriptions keep the order the models were deployed in and, for
   * each one, the order it declared its inputs in. Startup only.
   *
   * @param deployedModels every deployed model
   * @param instruments how many instruments the engine handles
   * @param runnerCounters where failed evaluations are counted
   * @return the table, indexed by kind of event and then by instrument id
   * @throws IllegalArgumentException if an input reads an instrument the engine does not handle
   */
  private static Cell[][] cellsOfDeployedModels(
      List<DeployedModel> deployedModels, int instruments, RunnerCounters runnerCounters) {
    Cell[][] table = emptyTable(instruments);
    for (DeployedModel deployed : deployedModels) {
      List<DeployedInput> inputs = deployed.inputs();
      SharedWindow<?>[] used = new SharedWindow<?>[inputs.size()];
      String[] names = new String[inputs.size()];
      Window<?>[] views = new Window<?>[inputs.size()];
      for (int i = 0; i < inputs.size(); i++) {
        DeployedInput input = inputs.get(i);
        if (input.instrumentId() >= instruments) {
          throw new IllegalArgumentException(
              "input '" + input.name() + "' reads an instrument the engine does not handle");
        }
        used[i] = cellOf(table, input).findOrAdd(input.eventType(), input.definition().window());
        names[i] = input.name();
        views[i] = used[i].window.view();
      }
      ModelRunner<?> runner =
          ModelRunner.of(deployed, new MutableModelInputs(names, views), runnerCounters);
      // Once per window: a deployment never declares the same window twice (DeployedModel)
      for (int i = 0; i < used.length; i++) {
        cellOf(table, inputs.get(i)).subscriptions().add(new Subscription(used[i], runner));
      }
    }
    return table;
  }

  /**
   * The cell of the events an input reads. Startup only.
   *
   * @param table the table of cells
   * @param input the input, of an instrument the engine handles
   * @return its cell
   */
  private static Cell cellOf(Cell[][] table, DeployedInput input) {
    return table[input.eventType().index()][input.instrumentId()];
  }

  /**
   * Checks that every deployment has an id of its own: outputs and the deployments topic are keyed
   * by it (ADR 0016). Startup only.
   *
   * @param deployedModels every deployed model
   * @throws IllegalArgumentException if two share an id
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
   * Creates the table with every cell empty. Startup only.
   *
   * @param instruments how many instruments the engine handles
   * @return the table, indexed by kind of event and then by instrument id
   */
  private static Cell[][] emptyTable(int instruments) {
    Cell[][] table = new Cell[MarketEventType.COUNT][instruments];
    for (Cell[] byInstrument : table) {
      Arrays.setAll(byInstrument, instrument -> new Cell(new ArrayList<>(), new ArrayList<>()));
    }
    return table;
  }

  /**
   * How many windows the table holds, for the log. Startup only.
   *
   * @param table the table of cells
   * @return the number of distinct windows
   */
  private static int windowCount(Cell[][] table) {
    int count = 0;
    for (Cell[] byInstrument : table) {
      for (Cell cell : byInstrument) {
        count += cell.windows().size();
      }
    }
    return count;
  }

  /**
   * What the evaluator does with the events of one kind and instrument: the windows to append them
   * to, and the models to run when one fires. The lists grow only while the table is built.
   *
   * @param windows the distinct windows on those events. Their order has no effect on any model
   * @param subscriptions which model reads which window, in the order the models run: as they were
   *     deployed and, for each one, as it declared its inputs, whatever the others declare
   */
  private record Cell(List<SharedWindow<?>> windows, List<Subscription> subscriptions) {

    /**
     * Appends an event to every window, each of which keeps whether it fired. Allocation-free.
     *
     * @param event an event of the cell's kind and instrument, valid only during this call
     */
    void append(MarketEvent event) {
      // By index: a for-each would allocate an iterator
      for (int i = 0; i < windows.size(); i++) {
        windows.get(i).append(event);
      }
    }

    /**
     * The window with a definition, created if no deployment declared it yet. A linear scan:
     * startup only, over the few windows of one instrument and kind.
     *
     * @param eventType the cell's kind of event
     * @param definition the window a deployment declares
     * @return the window, which every deployment that declares it shares
     */
    SharedWindow<?> findOrAdd(MarketEventType eventType, WindowDefinition definition) {
      for (SharedWindow<?> window : windows) {
        if (window.window.definition().equals(definition)) {
          return window;
        }
      }
      SharedWindow<?> added = new SharedWindow<>(EventWindow.of(eventType, definition));
      windows.add(added);
      return added;
    }
  }

  /**
   * A model that reads a window, and runs when it fires.
   *
   * @param window the window
   * @param runner the model's runner
   */
  private record Subscription(SharedWindow<?> window, ModelRunner<?> runner) {}

  /**
   * A window and whether the last event made it fire, kept until every window of the cell has that
   * event. Generic, so one table holds every kind of event.
   *
   * @param <E> the kind of event the window takes
   */
  private static final class SharedWindow<E extends MarketEvent> {

    private final EventWindow<E> window;
    // The window's view if the last event made it fire, null otherwise
    private @Nullable Window<E> fired = null;

    /**
     * Wraps a new window. Startup only.
     *
     * @param window the window
     */
    SharedWindow(EventWindow<E> window) {
      this.window = window;
    }

    /**
     * Appends an event to the window and keeps whether it fired. Allocation-free.
     *
     * @param event an event of the window's kind, valid only during this call
     */
    @SuppressWarnings("unchecked") // The table is indexed by the window's own kind of event
    void append(MarketEvent event) {
      fired = window.append((E) event);
    }
  }
}
