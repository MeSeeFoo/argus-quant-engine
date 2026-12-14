package com.argus.modelengine.application;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.application.port.out.AlertPublisher;
import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.Alert;
import com.argus.modelengine.domain.model.AlertRule;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelInputs;
import com.argus.modelengine.domain.model.OutputSource;
import com.argus.modelengine.domain.model.configuration.AlertMode;
import com.argus.modelengine.domain.model.configuration.AlertRuleConfiguration;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.model.configuration.ModelConfiguration.OutputPublishFailPolicy;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class PublisherServiceTest {

  private static final Instrument SAN = Instrument.parse("EUREX:SAN");
  private static final Instruments INSTRUMENTS = new Instruments(List.of(SAN));
  private static final DeploymentId ID = new DeploymentId(1);

  private final Transport aeron = new Transport();
  private final Transport kafka = new Transport();
  private final PublisherCounters counters = new PublisherCounters();

  @Test
  void publishesAnOutputToEveryPublisherOfItsKindInOrder() {
    List<Long> indicatorValues = new ArrayList<>();
    PublisherService service =
        new PublisherService(
            List.of(aeron, kafka),
            List.of((source, values) -> indicatorValues.add(values.valueMantissa(0))),
            4,
            counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.DROP));

    service.publish(alert.raise(Alert.Severity.INFO, "first"));

    assertThat(aeron.received).containsExactly("first");
    assertThat(kafka.received).containsExactly("first");
    assertThat(indicatorValues).as("only publishers of its kind").isEmpty();
    assertThat(counters.producedAlerts()).as("once, whatever the publishers").isEqualTo(1);
    assertThat(counters.producedIndicators()).isZero();
  }

  @Test
  void dropsWhatAPublisherRefusesUnderDrop() {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.DROP));

    aeron.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "lost"));
    aeron.up = true;
    service.publish(alert.raise(Alert.Severity.INFO, "next"));

    assertThat(aeron.received).containsExactly("next");
  }

  @Test
  void underRetryPublishesWhatWaitsOldestFirstBeforeTheNewOne() {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING));

    aeron.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    service.publish(alert.raise(Alert.Severity.WARNING, "second"));
    aeron.up = true;
    service.publish(alert.raise(Alert.Severity.CRITICAL, "third"));

    assertThat(aeron.received)
        .as("copies, not the reused alert")
        .containsExactly("first", "second", "third");
    assertThat(aeron.severities)
        .containsExactly(Alert.Severity.INFO, Alert.Severity.WARNING, Alert.Severity.CRITICAL);
  }

  @Test
  void eachPublisherRetriesOnlyWhatItFailedToPublish() {
    PublisherService service = new PublisherService(List.of(aeron, kafka), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING));

    kafka.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    kafka.up = true;
    service.publish(alert.raise(Alert.Severity.INFO, "second"));

    assertThat(aeron.received).as("never published twice").containsExactly("first", "second");
    assertThat(kafka.received).containsExactly("first", "second");
  }

  @Test
  void whatWaitsStaysInOrderWhileThePublisherIsDown() {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING));

    aeron.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    aeron.acceptOnly = 1;
    service.publish(alert.raise(Alert.Severity.INFO, "second"));
    assertThat(aeron.received)
        .as("it took the one waiting, then refused the new one, which waits")
        .containsExactly("first");

    service.publish(alert.raise(Alert.Severity.INFO, "third"));
    assertThat(aeron.received).as("still down: both wait").containsExactly("first");

    aeron.up = true;
    service.publish(alert.raise(Alert.Severity.INFO, "fourth"));
    assertThat(aeron.received).containsExactly("first", "second", "third", "fourth");
  }

  @Test
  void theNewOutputIsNotTriedWhileAnOlderOneWaits() {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING));

    aeron.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    service.publish(alert.raise(Alert.Severity.INFO, "second"));

    assertThat(aeron.attempts)
        .as("the oldest is tried again, and the new one waits behind it without being tried")
        .containsExactly("first", "first");
  }

  @Test
  void underDropNothingIsTriedAgain() {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.DROP));

    aeron.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    service.publish(alert.raise(Alert.Severity.INFO, "second"));

    assertThat(aeron.attempts).containsExactly("first", "second");
  }

  @Test
  void dropsTheOldestWhenThereIsNoRoomAndLogsIt(CapturedOutput log) {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 2, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING));

    aeron.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    service.publish(alert.raise(Alert.Severity.INFO, "second"));
    service.publish(alert.raise(Alert.Severity.INFO, "third"));
    aeron.up = true;
    service.publish(alert.raise(Alert.Severity.INFO, "fourth"));

    assertThat(aeron.received).containsExactly("second", "third", "fourth");
    assertThat(log)
        .contains("Dropped the oldest output of deployment 1 waiting for a publisher")
        .contains("(1 so far");
    assertThat(counters.droppedOutputs()).isEqualTo(1);
    assertThat(counters.producedAlerts()).as("retries are not new outputs").isEqualTo(4);
  }

  @Test
  void aPublisherThatThrowsNeitherStopsTheOthersNorEscapes(CapturedOutput log) {
    AlertPublisher broken =
        (source, alert) -> {
          throw new IllegalStateException("adapter bug");
        };
    PublisherService service = new PublisherService(List.of(broken, kafka), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.DROP));

    service.publish(alert.raise(Alert.Severity.INFO, "first"));

    assertThat(kafka.received).containsExactly("first");
    assertThat(log)
        .contains("A publisher threw on an output of deployment 1 instead of returning false")
        .contains("adapter bug");
    assertThat(counters.publisherFailures()).isEqualTo(1);
  }

  @Test
  void publishesIndicatorValuesThroughTheirOwnPublishers() {
    List<Long> received = new ArrayList<>();
    boolean[] up = {false};
    PublisherService service =
        new PublisherService(
            List.of(),
            List.of((source, values) -> up[0] && received.add(values.valueMantissa(0))),
            4,
            counters);
    Values model = new Values(OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING);
    DeployedModel deployed =
        DeployedModel.deploy(ID, model, Map.of("trades", SAN), Map.of(), INSTRUMENTS);
    service.register(deployed);
    IndicatorOutput output = (IndicatorOutput) deployed.output();

    service.publish(output.set(0, 1));
    up[0] = true;
    service.publish(output.set(0, 2));

    assertThat(received).as("the copy kept its value").containsExactly(1L, 2L);
    assertThat(counters.producedIndicators()).isEqualTo(2);
    assertThat(counters.producedAlerts()).isZero();
  }

  @Test
  void handsEveryPublisherTheDeploymentAndItsInstruments() {
    PublisherService service = new PublisherService(List.of(aeron, kafka), List.of(), 4, counters);
    Alert alert = alertOf(registered(service, OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING));

    kafka.up = false;
    service.publish(alert.raise(Alert.Severity.INFO, "first"));
    kafka.up = true;
    service.publish(alert.raise(Alert.Severity.INFO, "second"));

    OutputSource expected = new OutputSource(ID, List.of(SAN));
    assertThat(aeron.sources).containsOnly(expected);
    assertThat(kafka.sources).as("retries included").hasSize(3).containsOnly(expected);
    assertThat(kafka.sources.get(0))
        .as("the same object for every output of a deployment")
        .isSameAs(kafka.sources.get(2));
  }

  @Test
  void rejectsADeploymentItDoesNotKnowOrKnowsTwice() {
    PublisherService service = new PublisherService(List.of(aeron), List.of(), 4, counters);
    DeployedModel deployed = registered(service, OutputPublishFailPolicy.DROP);
    PublisherService other = new PublisherService(List.of(aeron), List.of(), 4, counters);

    assertThatThrownBy(() -> other.publish(deployed.output()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("not registered");
    assertThatThrownBy(() -> service.register(deployed))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("deployment 1 is already registered");
  }

  @Test
  void needsRoomForAtLeastOneOutputToRetry() {
    assertThatThrownBy(() -> new PublisherService(List.of(), List.of(), 0, counters))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least 1");
  }

  private static DeployedModel registered(
      PublisherService service, OutputPublishFailPolicy policy) {
    DeployedModel deployed =
        DeployedModel.deploy(ID, new Rule(policy), Map.of("trades", SAN), Map.of(), INSTRUMENTS);
    service.register(deployed);
    return deployed;
  }

  private static Alert alertOf(DeployedModel deployed) {
    return (Alert) deployed.output();
  }

  /** A transport that writes down what it publishes, and refuses everything while down. */
  private static final class Transport implements AlertPublisher {

    // Every call, published or not
    final List<String> attempts = new ArrayList<>();
    final List<String> received = new ArrayList<>();
    final List<Alert.Severity> severities = new ArrayList<>();
    final List<OutputSource> sources = new ArrayList<>();
    boolean up = true;
    // While down, how many more it accepts before refusing again; 0 refuses all
    int acceptOnly = 0;

    @Override
    public boolean publish(OutputSource source, Alert alert) {
      attempts.add(alert.message());
      sources.add(source);
      boolean accepts = up || acceptOnly > 0;
      if (!up && acceptOnly > 0) {
        acceptOnly--;
      }
      if (accepts) {
        received.add(alert.message());
        severities.add(alert.severity());
      }
      return accepts;
    }
  }

  /** A rule only deployed here: the tests raise its alert themselves. */
  private static final class Rule extends AlertRule {

    private final AlertRuleConfiguration configuration;

    Rule(OutputPublishFailPolicy policy) {
      this.configuration =
          AlertRuleConfiguration.builder()
              .input("trades", TRADE, WindowDefinition.sliding(1))
              .alert("message", "The message of the test", AlertMode.LEVEL)
              .outputPublishFailPolicy(policy)
              .build();
    }

    @Override
    public AlertRuleConfiguration modelConfiguration() {
      return configuration;
    }

    @Override
    public String name() {
      return "rule";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected @Nullable Alert evaluate(ModelInputs inputs) {
      // Never evaluated here
      return null;
    }
  }

  /** An indicator only deployed here: the tests set its values themselves. */
  private static final class Values extends Indicator {

    private final IndicatorConfiguration configuration;

    Values(OutputPublishFailPolicy policy) {
      this.configuration =
          IndicatorConfiguration.builder()
              .input("trades", TRADE, WindowDefinition.sliding(1))
              .output("value", "The value of the test")
              .outputPublishFailPolicy(policy)
              .build();
    }

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return configuration;
    }

    @Override
    public String name() {
      return "values";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
      // Never evaluated here
      return null;
    }
  }
}
