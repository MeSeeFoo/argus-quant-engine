package com.argus.modelengine.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.domain.marketdata.AggressorSide;
import com.argus.modelengine.domain.marketdata.BestBidAsk;
import com.argus.modelengine.domain.marketdata.Trade;
import com.argus.modelengine.domain.window.EventWindow;
import com.argus.modelengine.domain.window.Window;
import com.argus.modelengine.domain.window.WindowDefinition;
import org.junit.jupiter.api.Test;

class ModelInputsTest {

  private final EventWindow<Trade> tradeWindow = EventWindow.ofTrades(WindowDefinition.sliding(1));
  private final EventWindow<BestBidAsk> quoteWindow =
      EventWindow.ofBestBidAsks(WindowDefinition.sliding(1));
  private final MutableModelInputs inputs =
      new MutableModelInputs(
          new String[] {"trades", "quotes"},
          new Window<?>[] {tradeWindow.view(), quoteWindow.view()});

  @Test
  void aModelReadsEachInputByName() {
    tradeWindow.append(trade(1000));

    Window<Trade> trades = inputs.trades("trades");
    assertThat(trades.events()).hasSize(1);
    assertThat(trades.events()[0].tradeId()).isEqualTo(1000);
    assertThat(inputs.get("trades")).isSameAs(trades);
    assertThat(inputs.bestBidAsks("quotes").events()).isEmpty();
  }

  @Test
  void theWindowsAreAlwaysUpToDate() {
    Window<Trade> trades = inputs.trades("trades");

    tradeWindow.append(trade(1));
    tradeWindow.append(trade(2));

    assertThat(inputs.trades("trades")).isSameAs(trades);
    assertThat(trades.events()[0].tradeId()).isEqualTo(2);
  }

  @Test
  void saysWhichInputFiredFromItsWindow() {
    inputs.fired(tradeWindow.view(), 7, 1_000);
    assertThat(inputs.fired()).isEqualTo("trades");
    assertThat(inputs.triggerSequence()).as("the event that made it fire").isEqualTo(7);
    assertThat(inputs.triggerExchangeTimestamp()).isEqualTo(1_000);

    inputs.fired(quoteWindow.view(), 8, 2_000);
    assertThat(inputs.fired()).isEqualTo("quotes");
    assertThat(inputs.triggerSequence()).isEqualTo(8);
    assertThat(inputs.triggerExchangeTimestamp()).isEqualTo(2_000);
  }

  @Test
  void theNamesAreTheModelsNotTheWindows() {
    MutableModelInputs another =
        new MutableModelInputs(new String[] {"last_trade"}, new Window<?>[] {tradeWindow.view()});

    another.fired(tradeWindow.view(), 1, 1);

    assertThat(another.fired()).isEqualTo("last_trade");
    assertThat(another.trades("last_trade")).isSameAs(inputs.trades("trades"));
  }

  @Test
  void rejectsAWindowItDoesNotRead() {
    Window<Trade> other = EventWindow.ofTrades(WindowDefinition.sliding(1)).view();

    assertThatThrownBy(() -> inputs.fired(other, 1, 1))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("not one of the model's inputs");
  }

  @Test
  void needsOneNamePerWindow() {
    assertThatThrownBy(() -> new MutableModelInputs(new String[] {"trades"}, new Window<?>[0]))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("1 names given for 0 windows");
  }

  @Test
  void rejectsAnInputOfTheOtherKind() {
    assertThatThrownBy(() -> inputs.trades("quotes"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("BEST_BID_ASK");
    assertThatThrownBy(() -> inputs.bestBidAsks("trades"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("TRADE");
  }

  @Test
  void rejectsAnUnknownInputName() {
    assertThatThrownBy(() -> inputs.get("volume"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'volume'");
  }

  private static Trade trade(long tradeId) {
    return new SampleTrade(0, tradeId, 1, 2, tradeId, 100, 200, AggressorSide.BUY);
  }

  /** A trade with the values a test needs; a record, so its getters implement the interface. */
  private record SampleTrade(
      int instrumentId,
      long sequence,
      long exchangeTimestamp,
      long receiveTimestamp,
      long tradeId,
      long priceMantissa,
      long quantityMantissa,
      AggressorSide aggressorSide)
      implements Trade {}
}
