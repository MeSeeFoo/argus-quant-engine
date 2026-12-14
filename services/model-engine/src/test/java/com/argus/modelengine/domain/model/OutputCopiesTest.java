package com.argus.modelengine.domain.model;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;

import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.EventWindow;
import com.argus.modelengine.domain.window.Window;
import com.argus.modelengine.domain.window.WindowDefinition;
import com.argus.modelengine.utils.CircularBuffer;
import org.junit.jupiter.api.Test;

class OutputCopiesTest {

  @Test
  void copiesEveryValueOfAnIndicator() {
    IndicatorOutput output =
        new IndicatorOutput(
            IndicatorConfiguration.builder()
                .input("trades", TRADE, WindowDefinition.sliding(1))
                .output("first", "First value")
                .output("second", "Second value")
                .build());
    CircularBuffer<IndicatorOutput> copies = OutputCopies.circularBufferFor(output, 2);

    output.triggeredBy(triggeredBy(7, 1_000));
    copies.add(output.set(0, 1).set(1, 10));
    output.reset().triggeredBy(triggeredBy(8, 2_000));

    assertThat(copies.oldest()).isNotSameAs(output);
    assertThat(copies.oldest().size()).isEqualTo(2);
    assertThat(copies.oldest().valueMantissa(0)).isEqualTo(1);
    assertThat(copies.oldest().valueMantissa(1)).isEqualTo(10);
    assertThat(copies.oldest().triggerSequence()).as("its own trigger").isEqualTo(7);
    assertThat(copies.oldest().triggerExchangeTimestamp()).isEqualTo(1_000);
  }

  @Test
  void copiesAnAlert() {
    Alert alert = new Alert();
    CircularBuffer<Alert> copies = OutputCopies.circularBufferFor(alert, 2);

    alert.triggeredBy(triggeredBy(7, 1_000));
    copies.add(alert.raise(Alert.Severity.CRITICAL, "a trade above the limit"));
    alert.reset();
    alert.triggeredBy(triggeredBy(8, 2_000));

    assertThat(copies.oldest()).isNotSameAs(alert);
    assertThat(copies.oldest().raised()).isTrue();
    assertThat(copies.oldest().severity()).isEqualTo(Alert.Severity.CRITICAL);
    assertThat(copies.oldest().message()).isEqualTo("a trade above the limit");
    assertThat(copies.oldest().triggerSequence()).as("its own trigger").isEqualTo(7);
    assertThat(copies.oldest().triggerExchangeTimestamp()).isEqualTo(1_000);
  }

  /**
   * Inputs whose window fired on an event.
   *
   * @param sequence the event's sequence
   * @param exchangeTimestamp its exchange timestamp
   * @return the inputs, with that event recorded as the trigger
   */
  private static ModelInputs triggeredBy(long sequence, long exchangeTimestamp) {
    Window<?> trades = EventWindow.ofTrades(WindowDefinition.sliding(1)).view();
    MutableModelInputs inputs =
        new MutableModelInputs(new String[] {"trades"}, new Window<?>[] {trades});
    inputs.fired(trades, sequence, exchangeTimestamp);
    return inputs;
  }
}
