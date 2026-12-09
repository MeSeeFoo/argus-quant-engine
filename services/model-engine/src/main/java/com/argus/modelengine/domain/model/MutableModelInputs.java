package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.marketdata.BestBidAsk;
import com.argus.modelengine.domain.marketdata.MarketEventType;
import com.argus.modelengine.domain.marketdata.Trade;
import com.argus.modelengine.domain.window.Window;

/**
 * The engine's side of {@link ModelInputs}: the evaluator tells it which window {@linkplain
 * #fired(Window, long, long) fired}, and on which event, just before it runs the model. Models only
 * see the read-only interface.
 *
 * <p>It holds the windows' views only, never the windows themselves: what a model reads stays apart
 * from what the engine appends to. The names are the model's: a view may be shared by deployments
 * that declared the same window, each naming it as its own input.
 *
 * <p>It is given every view at startup, so an input that has not fired is read as it is at that
 * moment: the view is the same object its window keeps filling. Created once per deployment, at
 * startup, by the evaluator. Used only on the evaluator thread. Allocation-free.
 */
public final class MutableModelInputs implements ModelInputs {

  private final String[] names;
  private final Window<?>[] windows;
  private int fired = 0;
  // The event that triggered the evaluation: 0 before the first one
  private long triggerSequence = 0;
  private long triggerExchangeTimestamp = 0;

  /**
   * Creates the inputs of a deployment. Startup only.
   *
   * @param names the name of each input, in the order the model declared them
   * @param windows the view of each input's window, in the same order
   * @throws IllegalArgumentException if there is not one name per window
   */
  public MutableModelInputs(String[] names, Window<?>[] windows) {
    if (names.length != windows.length) {
      throw new IllegalArgumentException(
          names.length + " names given for " + windows.length + " windows");
    }
    this.names = names.clone();
    this.windows = windows.clone();
  }

  @Override
  public Window<?> get(String name) {
    return windows[indexOf(name)];
  }

  @Override
  @SuppressWarnings("unchecked") // Checked: the input reads trades
  public Window<Trade> trades(String name) {
    return (Window<Trade>) windows[indexOf(name, MarketEventType.TRADE)];
  }

  @Override
  @SuppressWarnings("unchecked") // Checked: the input reads top-of-book updates
  public Window<BestBidAsk> bestBidAsks(String name) {
    return (Window<BestBidAsk>) windows[indexOf(name, MarketEventType.BEST_BID_ASK)];
  }

  @Override
  public String fired() {
    return names[fired];
  }

  @Override
  public long triggerSequence() {
    return triggerSequence;
  }

  @Override
  public long triggerExchangeTimestamp() {
    return triggerExchangeTimestamp;
  }

  /**
   * Records which input fired, and the event that made it fire, just before the model runs. The
   * input is the one whose view is that window: a linear scan by identity, over a handful of
   * inputs. Evaluator thread. Allocation-free.
   *
   * @param window the view of the window that fired, which the evaluator got from appending to it
   * @param triggerSequence the gateway's {@code sequence} of the event appended
   * @param triggerExchangeTimestamp its {@code exchangeTimestamp}, in epoch nanoseconds
   * @throws IllegalArgumentException if it is not the view of one of these inputs
   */
  public void fired(Window<?> window, long triggerSequence, long triggerExchangeTimestamp) {
    fired = indexOf(window);
    this.triggerSequence = triggerSequence;
    this.triggerExchangeTimestamp = triggerExchangeTimestamp;
  }

  /**
   * The position of the input whose view is a window.
   *
   * @param window a window's view
   * @return its position
   * @throws IllegalArgumentException if no input has that view
   */
  private int indexOf(Window<?> window) {
    for (int i = 0; i < windows.length; i++) {
      if (windows[i] == window) {
        return i;
      }
    }
    throw new IllegalArgumentException("the window is not one of the model's inputs");
  }

  /**
   * The position of an input of a given kind of event.
   *
   * @param name the input's name
   * @param eventType the kind of event it must read
   * @return its position
   * @throws IllegalArgumentException if there is no such input, or it reads another kind
   */
  private int indexOf(String name, MarketEventType eventType) {
    int index = indexOf(name);
    if (windows[index].eventType() != eventType) {
      throw new IllegalArgumentException(
          "input '" + name + "' reads " + windows[index].eventType() + ", not " + eventType);
    }
    return index;
  }

  /**
   * The position of an input. A linear scan: a model has a handful of inputs, and comparing names
   * allocates nothing.
   *
   * @param name the input's name
   * @return its position
   * @throws IllegalArgumentException if the model declared no input with that name
   */
  private int indexOf(String name) {
    for (int i = 0; i < names.length; i++) {
      if (names[i].equals(name)) {
        return i;
      }
    }
    throw new IllegalArgumentException("the model declares no input '" + name + "'");
  }
}
