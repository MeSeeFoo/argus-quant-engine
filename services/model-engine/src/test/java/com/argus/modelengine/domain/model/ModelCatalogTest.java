package com.argus.modelengine.domain.model;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.util.List;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ModelCatalogTest {

  private final ModelCatalog catalog =
      new ModelCatalog(
          List.of(model("last", "1.0.0"), model("last", "1.1.0"), model("sma", "2.0.0")));

  @Test
  void createsANewModelOfTheExactVersionEachTime() {
    Model first = catalog.create("last", "1.0.0");
    Model second = catalog.create("last", "1.0.0");

    assertThat(first).as("a model object serves one deployment").isNotSameAs(second);
    assertThat(first.version()).isEqualTo("1.0.0");
    assertThat(catalog.create("last", "1.1.0").version()).isEqualTo("1.1.0");
  }

  @Test
  void saysWhatItKnowsWhenTheModelOrItsVersionIsUnknown() {
    assertThatThrownBy(() -> catalog.create("lost", "1.0.0"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("unknown model 'lost'; known: [last, sma]");
    assertThatThrownBy(() -> catalog.create("last", "1.2.0"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("model 'last' has no version '1.2.0'; available: [1.0.0, 1.1.0]");
  }

  @Test
  void rejectsTheSameNameAndVersionTwice() {
    assertThatThrownBy(
            () -> new ModelCatalog(List.of(model("last", "1.0.0"), model("last", "1.0.0"))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("two models are named 'last' with version 1.0.0");
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.1.0", "1.0.0", "12.34.56"})
  void acceptsAVersionOfThreeNumbers(String version) {
    ModelCatalog one = new ModelCatalog(List.of(model("last", version)));

    assertThat(one.create("last", version).version()).isEqualTo(version);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "1",
        "1.0",
        "1.0.0.0",
        "01.0.0",
        "v1.0.0",
        "1.0.0-SNAPSHOT",
        "1.-1.0",
        "1.0.0\n"
      })
  void rejectsAnyOtherVersion(String version) {
    assertThatThrownBy(() -> new ModelCatalog(List.of(model("last", version))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "model 'last' has version '"
                + version
                + "': it must be MAJOR.MINOR.PATCH, such as 1.4.2");
  }

  private static Supplier<Model> model(String name, String version) {
    return () -> new Named(name, version);
  }

  /** An indicator of which only the name and the version matter. */
  private static final class Named extends Indicator {

    private final String name;
    private final String version;

    Named(String name, String version) {
      this.name = name;
      this.version = version;
    }

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return IndicatorConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.sliding(1))
          .output("last", "Price of the last trade")
          .build();
    }

    @Override
    public String name() {
      return name;
    }

    @Override
    public String version() {
      return version;
    }

    @Override
    protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
      // Never evaluated here: these tests only create it
      return null;
    }
  }
}
