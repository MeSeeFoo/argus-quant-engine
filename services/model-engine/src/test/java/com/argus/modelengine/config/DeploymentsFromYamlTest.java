package com.argus.modelengine.config;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.agent.AgentLifecycle;
import com.argus.modelengine.application.Deployer;
import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentDefinition;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.Model;
import com.argus.modelengine.domain.model.ModelCatalog;
import com.argus.modelengine.domain.model.ModelInputs;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ByteArrayResource;

/** Deployments from the YAML a user writes to the models the evaluator runs. */
@ExtendWith(OutputCaptureExtension.class)
class DeploymentsFromYamlTest {

  private static final String ENGINE =
      """
      argus:
        model-engine:
          instruments: BINANCE:BTCUSDT, BINANCE:ETHUSDT
          ring-size: 64
          backpressure: drop-oldest
          output-retry-buffer-size: 4
      """;

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(ModelEngineConfiguration.class, Models.class);

  private final Deployer deployer =
      new Deployer(
          new ModelCatalog(List.<Supplier<Model>>of(LastPrice::new)),
          new Instruments(
              List.of(Instrument.parse("BINANCE:BTCUSDT"), Instrument.parse("BINANCE:ETHUSDT"))));

  @Test
  void deploysEveryDeploymentWithAModelOfItsOwn() {
    runner
        .withInitializer(
            yaml(
                """
                    deployments:
                      - id: 1
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                        parameters:
                          min_quantity: "12345678901.12345678"
                      - id: 2
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:ETHUSDT
                """))
        .run(
            context -> {
              ModelEngineProperties properties = context.getBean(ModelEngineProperties.class);
              List<DeployedModel> deployed = deployer.deploy(properties.deploymentDefinitions());

              assertThat(deployed)
                  .extracting(DeployedModel::id)
                  .containsExactly(new DeploymentId(1), new DeploymentId(2));
              assertThat(deployed.get(0).inputs().get(0).instrument())
                  .isEqualTo(Instrument.parse("BINANCE:BTCUSDT"));
              assertThat(deployed.get(0).parameters().decimal("min_quantity"))
                  .as("a quoted decimal is exact")
                  .isEqualByComparingTo("12345678901.12345678");
              assertThat(deployed.get(1).parameters().decimal("min_quantity"))
                  .as("the default")
                  .isEqualByComparingTo("0.5");
              assertThat(deployed.get(0).model()).isNotSameAs(deployed.get(1).model());
            });
  }

  @Test
  void startsTheEvaluatorWithTheConfiguredDeployments(CapturedOutput output) {
    runner
        .withInitializer(
            yaml(
                """
                    deployments:
                      - id: 7
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                """))
        .run(
            context -> {
              assertThat(context).hasNotFailed().hasSingleBean(AgentLifecycle.class);
              assertThat(output)
                  .contains(
                      "Deployed deployment 7: model last-price 1.0.0 with inputs"
                          + " [last_trades=BINANCE:BTCUSDT] and parameters [min_quantity=0.5]")
                  .contains("Evaluating 1 deployed models, with 1 windows");
            });
  }

  @Test
  void failsTheStartupListingEveryInvalidDeployment() {
    runner
        .withInitializer(
            yaml(
                """
                    deployments:
                      - id: 1
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                      - id: 2
                        model: last-prize
                        version: 1.0.0
                      - id: 3
                        model: last-price
                        version: 9.0.0
                      - id: 4
                        model: last-price
                        version: 1.0.0
                      - id: 5
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BTCUSDT
                      - id: 6
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                          quotes: BINANCE:BTCUSDT
                      - id: 7
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                        parameters:
                          min_quantity: -1
                      - model: last-price
                        version: 1.0.0
                      - id: 9
                """))
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessage(
                        """
                        invalid deployments: 8
                          deployment 2: unknown model 'last-prize'; known: [last-price]
                          deployment 3: model 'last-price' has no version '9.0.0'; available: [1.0.0]
                          deployment 4: no instrument for input 'last_trades'
                          deployment 5: instrument must be VENUE:SYMBOL: 'BTCUSDT'
                          deployment 6: instruments given for inputs the model does not declare: [quotes]
                          deployment 7: parameter 'min_quantity' is -1, outside 0..90000000000
                          a deployment id must be at least 1, was 0
                          deployment 9: unknown model ''; known: [last-price]"""));
  }

  @Test
  void aParameterLeftBlankOrNotANumberFailsTheStartupInsteadOfTakingItsDefault() {
    runner
        .withInitializer(
            yaml(
                """
                    deployments:
                      - id: 1
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                        parameters:
                          min_quantity:
                      - id: 2
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                        parameters:
                          min_quantity: a lot
                """))
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessage(
                        """
                        invalid deployments: 2
                          deployment 1: parameter 'min_quantity' has no value
                          deployment 2: parameter 'min_quantity' is not a number: 'a lot'"""));
  }

  @Test
  void aModelObjectGivenTwiceFailsTheStartupNamingTheDeployment() {
    LastPrice shared = new LastPrice();
    Deployer sharing =
        new Deployer(
            new ModelCatalog(List.<Supplier<Model>>of(() -> shared)),
            new Instruments(List.of(Instrument.parse("BINANCE:BTCUSDT"))));
    Map<String, String> bindings = Map.of("last_trades", "BINANCE:BTCUSDT");

    assertThatThrownBy(
            () ->
                sharing.deploy(
                    List.of(
                        new DeploymentDefinition(1, "last-price", "1.0.0", bindings, Map.of()),
                        new DeploymentDefinition(2, "last-price", "1.0.0", bindings, Map.of()),
                        new DeploymentDefinition(3, "unknown", "1.0.0", bindings, Map.of()))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("invalid deployments: 2")
        .hasMessageContaining("deployment 2: an indicator object serves one deployment")
        .hasMessageContaining("deployment 3: unknown model");
  }

  @Test
  void failsTheStartupWhenTwoDeploymentsShareAnId() {
    runner
        .withInitializer(
            yaml(
                """
                    deployments:
                      - id: 1
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:BTCUSDT
                      - id: 1
                        model: last-price
                        version: 1.0.0
                        instruments:
                          last_trades: BINANCE:ETHUSDT
                """))
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessage("deployment 1 is configured twice"));
  }

  @Test
  void runsNoDeploymentByDefault() {
    runner
        .withInitializer(yaml(""))
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context.getBean(ModelEngineProperties.class).deployments()).isEmpty();
            });
  }

  /**
   * Adds the engine's YAML to the environment, read as Spring Boot reads {@code application.yml}.
   *
   * @param deployments the {@code deployments} list, indented as a property of the engine
   * @return what adds it to a context
   */
  private static ApplicationContextInitializer<ConfigurableApplicationContext> yaml(
      String deployments) {
    byte[] content = (ENGINE + deployments).getBytes(StandardCharsets.UTF_8);
    return context -> {
      try {
        new YamlPropertySourceLoader()
            .load("test.yml", new ByteArrayResource(content))
            .forEach(context.getEnvironment().getPropertySources()::addLast);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    };
  }

  /**
   * The models of the tests, each declared as a bean, as a real one is. Not a
   * {@code @Configuration}, which the tests that start the whole engine would find and load.
   */
  static class Models {

    @Bean
    Supplier<Model> lastPrice() {
      return LastPrice::new;
    }
  }

  /** An indicator with names that need an underscore and a decimal parameter. */
  private static final class LastPrice extends Indicator {

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return IndicatorConfiguration.builder()
          .input("last_trades", TRADE, WindowDefinition.sliding(1))
          .decimalParameter(
              "min_quantity", BigDecimal.ZERO, new BigDecimal("90000000000"), new BigDecimal("0.5"))
          .output("last", "Price of the last trade")
          .build();
    }

    @Override
    public String name() {
      return "last-price";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
      // Never evaluated here: these tests only deploy it
      return null;
    }
  }
}
