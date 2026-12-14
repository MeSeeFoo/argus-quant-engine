package com.argus.modelengine.domain.model.configuration;

/**
 * How the engine turns what an {@link com.argus.modelengine.domain.model.AlertRule} says on each
 * evaluation into alerts. The rule only says whether its condition holds now; the engine keeps
 * whether the alert is armed, per deployment, so the behaviour is the same for every rule,
 * testable, and identical in a replay. Applied by {@link
 * com.argus.modelengine.domain.model.AlertArming}.
 */
public enum AlertMode {

  /** Raises on every evaluation where the condition holds, for as long as it holds. */
  LEVEL,

  /**
   * Raises once when the condition starts to hold, and again only after an evaluation where it no
   * longer holds.
   */
  EDGE,

  /**
   * Raises once when the condition starts to hold, and again only after the rule says the alert is
   * {@linkplain com.argus.modelengine.domain.model.AlertRule#cleared cleared}: a separate, stricter
   * condition, such as a price back below a lower threshold, so a value that hovers around one
   * threshold does not raise on every crossing.
   */
  HYSTERESIS
}
