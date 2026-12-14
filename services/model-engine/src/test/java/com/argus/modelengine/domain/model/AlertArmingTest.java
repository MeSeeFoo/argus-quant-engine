package com.argus.modelengine.domain.model;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.domain.model.configuration.AlertMode;
import com.argus.modelengine.domain.model.configuration.AlertRuleConfiguration;
import com.argus.modelengine.domain.window.Window;
import com.argus.modelengine.domain.window.WindowDefinition;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * How each {@link AlertMode} turns a rule's condition into alerts. The rule follows a script: on
 * each evaluation, whether its condition holds ({@code H}) or not ({@code .}, or {@code r} when it
 * returns its alert without raising it), and for hysteresis whether it is cleared ({@code C}).
 */
class AlertArmingTest {

  private final ModelInputs inputs = new MutableModelInputs(new String[0], new Window<?>[0]);

  @Test
  void levelRaisesOnEveryEvaluationWhereTheConditionHolds() {
    assertThat(raised(AlertMode.LEVEL, "HH.H", "")).isEqualTo("RR.R");
  }

  @Test
  void edgeRaisesOnceUntilTheConditionStopsHolding() {
    assertThat(raised(AlertMode.EDGE, "HHH.HH", "")).isEqualTo("R...R.");
  }

  @Test
  void hysteresisRaisesAgainOnlyOnceCleared() {
    // Raised on the first H; the condition flickers but it is only cleared on the fourth step
    assertThat(raised(AlertMode.HYSTERESIS, "H.H.HH", "...C..")).isEqualTo("R...R.");
  }

  @Test
  void hysteresisIsEdgeWhenTheRuleKeepsTheDefaultClearing() {
    assertThat(raised(AlertMode.HYSTERESIS, "HH.H", null)).isEqualTo("R..R");
  }

  @Test
  void anAlertReturnedWithoutRaisingItMeansTheConditionDoesNotHold() {
    for (AlertMode mode : AlertMode.values()) {
      assertThat(raised(mode, "rr.Hr", null))
          .as("%s: only the raised one is an alert, and nothing before it disarms", mode)
          .isEqualTo("...R.");
    }
  }

  @Test
  void anAlertReturnedWithoutRaisingItArmsAnEdgeAgain() {
    assertThat(raised(AlertMode.EDGE, "HHrH", null)).isEqualTo("R..R");
  }

  @Test
  void lowersTheAlertBeforeEachEvaluation() {
    ScriptedRule rule = deployed(new ScriptedRule(AlertMode.LEVEL, ".", ""));
    rule.alert().raise(Alert.Severity.CRITICAL, "left over");

    new AlertArming(AlertMode.LEVEL).evaluate(rule, inputs);

    assertThat(rule.alert().raised()).isFalse();
  }

  @Test
  void aRuleMustReturnItsOwnAlert() {
    ScriptedRule other = deployed(new ScriptedRule(AlertMode.LEVEL, "H", ""));
    ScriptedRule rule =
        deployed(
            new ScriptedRule(AlertMode.LEVEL, "H", "") {
              @Override
              protected Alert evaluate(ModelInputs inputs) {
                return other.alert();
              }
            });

    assertThatThrownBy(() -> rule.resetAndEvaluate(inputs))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("its own alert()");
  }

  @Test
  void startsArmed() {
    assertThat(new AlertArming(AlertMode.EDGE).armed()).isTrue();
  }

  private String raised(AlertMode mode, String holds, @Nullable String cleared) {
    ScriptedRule rule = deployed(new ScriptedRule(mode, holds, cleared));
    AlertArming arming = new AlertArming(mode);
    StringBuilder raised = new StringBuilder();
    for (int i = 0; i < holds.length(); i++) {
      raised.append(arming.evaluate(rule, inputs) == null ? '.' : 'R');
      rule.step++;
    }
    return raised.toString();
  }

  /** Gives a rule its alert, as a deployment does. */
  private static ScriptedRule deployed(ScriptedRule rule) {
    rule.bind(new Alert());
    return rule;
  }

  /** A rule whose condition, and clearing, follow a script, one character per evaluation. */
  private static class ScriptedRule extends AlertRule {

    private final AlertRuleConfiguration configuration;
    private final String holds;
    private final @Nullable String cleared;
    int step = 0;

    ScriptedRule(AlertMode mode, String holds, @Nullable String cleared) {
      this.configuration =
          AlertRuleConfiguration.builder()
              .input("trades", TRADE, WindowDefinition.sliding(1))
              .alert("scripted", "Follows a script", mode)
              .build();
      this.holds = holds;
      this.cleared = cleared;
    }

    @Override
    public AlertRuleConfiguration modelConfiguration() {
      return configuration;
    }

    @Override
    public String name() {
      return "scripted";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected @Nullable Alert evaluate(ModelInputs inputs) {
      return switch (holds.charAt(step)) {
        case 'H' -> alert().raise(Alert.Severity.WARNING, "scripted");
        case 'r' -> alert();
        default -> null;
      };
    }

    @Override
    protected boolean cleared(ModelInputs inputs) {
      return cleared == null ? super.cleared(inputs) : cleared.charAt(step) == 'C';
    }
  }
}
