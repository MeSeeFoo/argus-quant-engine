package com.argus.modelengine.domain.model;

/**
 * The alert of one deployment of an {@link AlertRule}. The engine allocates it once per deployment
 * and lowers it before each evaluation; the rule reaches it through {@link AlertRule#alert()} and
 * {@linkplain #raise raises} it when its condition holds. Whether that is published depends on the
 * rule's {@link com.argus.modelengine.domain.model.configuration.AlertMode}. It carries the event
 * that triggered the evaluation; the engine adds the deployment, its instruments and the time it is
 * published.
 *
 * <p>Only the engine creates it, when it deploys the rule ({@link DeployedModel#deploy}): a rule
 * never does. Used only on the evaluator thread; the engine reads it after each evaluation.
 */
public final class Alert implements ModelOutput {

  private Severity severity = Severity.INFO;
  private String message = "";
  private boolean raised = false;
  // Stamped by AlertRule before each evaluation: 0 before the first one
  private long triggerSequence = 0;
  private long triggerExchangeTimestamp = 0;

  /** Startup only; only {@link DeployedModel} calls it, so rules cannot create their own. */
  Alert() {}

  /**
   * Raises the alert: the rule's condition holds now. Allocation-free, as long as the message is a
   * constant or reused: building a string allocates.
   *
   * @param severity how serious it is
   * @param message what it says, published as UTF-8
   * @return this alert, so a rule can return it directly
   */
  public Alert raise(Severity severity, String message) {
    this.severity = severity;
    this.message = message;
    this.raised = true;
    return this;
  }

  /**
   * Whether the rule raised the alert in this evaluation.
   *
   * @return {@code true} if raised
   */
  public boolean raised() {
    return raised;
  }

  /**
   * How serious the alert is.
   *
   * @return its severity
   */
  public Severity severity() {
    return severity;
  }

  /**
   * A human-readable message.
   *
   * @return the message
   */
  public String message() {
    return message;
  }

  /** Lowers the alert. The engine calls it before each evaluation. Allocation-free. */
  public void reset() {
    raised = false;
  }

  /**
   * Whether the rule raised the alert in this evaluation; if not, nothing is published.
   *
   * @return {@code true} if raised
   */
  @Override
  public boolean hasValue() {
    return raised;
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
   * Records the event that triggers the coming evaluation. Engine only: {@link AlertRule} calls it
   * before evaluating, so a rule cannot change it. Allocation-free.
   *
   * @param inputs the rule's inputs, with the triggering event recorded
   */
  void triggeredBy(ModelInputs inputs) {
    triggerSequence = inputs.triggerSequence();
    triggerExchangeTimestamp = inputs.triggerExchangeTimestamp();
  }

  /**
   * Overwrites this alert with another, its trigger included, to keep a copy that is published
   * again ({@link OutputCopies}). Engine only: package-private, so a rule cannot. Allocation-free.
   *
   * @param source the alert to copy
   */
  void copyFrom(Alert source) {
    severity = source.severity;
    message = source.message;
    raised = source.raised;
    triggerSequence = source.triggerSequence;
    triggerExchangeTimestamp = source.triggerExchangeTimestamp;
  }

  /** How serious an alert is: the values of the SBE contract's {@code Severity}. */
  public enum Severity {
    /** Worth knowing. */
    INFO,
    /** Needs attention. */
    WARNING,
    /** Needs action now. */
    CRITICAL
  }
}
