package com.argus.modelengine.testmodel;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;

import com.argus.modelengine.domain.marketdata.Trade;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelInputs;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.Window;
import com.argus.modelengine.domain.window.WindowDefinition;

/**
 * A test model that runs once per slice of {@value #TRADES} trades: their volume, and how long the
 * slice took in event time, from its first trade to the window's "now".
 */
public final class SliceVolume extends Indicator {

  /** Trades in each slice. */
  public static final int TRADES = 5;

  // A Decimal64 mantissa of seconds counts units of 10 ns
  private static final long NANOS_PER_UNIT = 10;

  private final IndicatorConfiguration configuration =
      IndicatorConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.tumbling(TRADES))
          .output("volume", "Quantity traded in the slice")
          .output("duration", "Seconds from the first trade of the slice to the last")
          .build();

  @Override
  public String name() {
    return "slice-volume";
  }

  @Override
  public String version() {
    return "1.0.0";
  }

  @Override
  public IndicatorConfiguration modelConfiguration() {
    return configuration;
  }

  @Override
  protected IndicatorOutput evaluate(ModelInputs inputs) {
    Window<Trade> trades = inputs.trades("trades");
    long volume = 0;
    for (Trade trade : trades.events()) {
      volume += trade.quantityMantissa();
    }
    long duration = trades.now() - trades.events()[0].exchangeTimestamp();
    return output().set("volume", volume).set("duration", duration / NANOS_PER_UNIT);
  }
}
