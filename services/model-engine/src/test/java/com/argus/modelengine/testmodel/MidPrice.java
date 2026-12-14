package com.argus.modelengine.testmodel;

import static com.argus.modelengine.domain.marketdata.MarketEventType.BEST_BID_ASK;

import com.argus.modelengine.domain.marketdata.BestBidAsk;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelInputs;
import com.argus.modelengine.domain.model.ModelParameters;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/**
 * A test model that runs on every event: the mid price and the spread of each top-of-book update.
 * It has nothing to publish while the spread is wider than its parameter {@code max_spread}.
 */
public final class MidPrice extends Indicator {

  private final IndicatorConfiguration configuration =
      IndicatorConfiguration.builder()
          .input("quotes", BEST_BID_ASK, WindowDefinition.sliding(1))
          .decimalParameter(
              "max_spread", BigDecimal.ZERO, new BigDecimal("1000000"), new BigDecimal("1000000"))
          .output("mid", "Price halfway between the best bid and the best ask")
          .output("spread", "Best ask minus best bid")
          .build();
  private long maxSpreadMantissa = 0;

  @Override
  public String name() {
    return "mid-price";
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
  protected void configure(ModelParameters parameters) {
    maxSpreadMantissa = parameters.decimalMantissa("max_spread");
  }

  @Override
  protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
    BestBidAsk quote = inputs.bestBidAsks("quotes").events()[0];
    long bid = quote.bidPriceMantissa();
    long spread = quote.askPriceMantissa() - bid;
    if (spread > maxSpreadMantissa) {
      return null;
    }
    return output().set("mid", bid + spread / 2).set("spread", spread);
  }
}
