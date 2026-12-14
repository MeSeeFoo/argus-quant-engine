package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.configuration.InputDefinition;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * A model bound to its instruments and parameters, as the engine runs it (ADR 0014): which
 * deployment it is, each input the model declared, joined with the instrument the deployment chose,
 * and the value of each of its parameters. The same model may be deployed several times, each with
 * an id and a model object of its own, since the object holds the deployment's outputs, parameters
 * and state. Created at startup with {@link #deploy}. Immutable.
 *
 * @param id which deployment it is
 * @param model the model to evaluate
 * @param inputs its inputs, in the order the model declared them, at least one
 * @param parameters the values of its parameters, checked against the ranges it declares
 */
public record DeployedModel(
    DeploymentId id, Model model, List<DeployedInput> inputs, ModelParameters parameters) {

  /**
   * Copies the inputs, so the record stays immutable, and checks them.
   *
   * @throws IllegalArgumentException if there are no inputs, or two of them read the same window:
   *     the same kind of event of the same instrument, in the same window. The engine runs both on
   *     one window, so the model could not tell which of the two fired
   */
  public DeployedModel {
    inputs = List.copyOf(inputs);
    if (inputs.isEmpty()) {
      throw new IllegalArgumentException("a deployed model needs at least one input");
    }
    for (int i = 0; i < inputs.size(); i++) {
      for (int j = i + 1; j < inputs.size(); j++) {
        if (readTheSameWindow(inputs.get(i), inputs.get(j))) {
          throw new IllegalArgumentException(
              "inputs '"
                  + inputs.get(i).name()
                  + "' and '"
                  + inputs.get(j).name()
                  + "' read the same window of "
                  + inputs.get(i).instrument());
        }
      }
    }
  }

  /**
   * Deploys a model on instruments with parameters: joins each input the model declared with the
   * instrument the deployment chose for it, and checks the parameters against the ranges it
   * declares. Then it allocates the deployment's outputs and gives them to the model, and lets the
   * model read its parameters. Startup only.
   *
   * @param id which deployment it is: every message of a deployment that fails starts with it
   * @param model the model, an object no other deployment uses
   * @param instruments the deployment's choice: the instrument of each input, by input name
   * @param parameters the deployment's values, by parameter name; a parameter left out takes its
   *     default
   * @param engineInstruments the instruments the engine handles, which number them
   * @return the deployed model
   * @throws IllegalArgumentException if an input has no instrument, a name is not an input or a
   *     parameter of the model, an instrument is not one the engine handles, two inputs read the
   *     same window, or a parameter's value is not of its type or is outside its range
   * @throws IllegalStateException if the model object is already deployed
   */
  public static DeployedModel deploy(
      DeploymentId id,
      Model model,
      Map<String, Instrument> instruments,
      Map<String, BigDecimal> parameters,
      Instruments engineInstruments) {
    try {
      return bindAndDeploy(id, model, instruments, parameters, engineInstruments);
    } catch (IllegalArgumentException invalid) {
      // Startup reads many deployments: the message says which one is wrong
      throw new IllegalArgumentException(id + ": " + invalid.getMessage(), invalid);
    }
  }

  /**
   * The output the engine allocated for this deployment, the one object its model returns every
   * time: what the engine publishes, and how it recognises the deployment when it does.
   *
   * @return the indicator's values or the rule's alert
   * @throws IllegalStateException if the model was not deployed with {@link #deploy}
   */
  public ModelOutput output() {
    return switch (model) {
      case Indicator indicator -> indicator.output();
      case AlertRule rule -> rule.alert();
    };
  }

  /**
   * What {@link #deploy} does, before it adds the deployment to a message about what is wrong.
   *
   * @param id which deployment it is
   * @param model the model
   * @param instruments the instrument of each input, by input name
   * @param parameters the deployment's values, by parameter name
   * @param engineInstruments the instruments the engine handles
   * @return the deployed model
   * @throws IllegalArgumentException if the deployment is not valid, as {@link #deploy} says
   * @throws IllegalStateException if the model object is already deployed
   */
  private static DeployedModel bindAndDeploy(
      DeploymentId id,
      Model model,
      Map<String, Instrument> instruments,
      Map<String, BigDecimal> parameters,
      Instruments engineInstruments) {
    List<DeployedInput> deployed = new ArrayList<>();
    for (InputDefinition input : model.modelConfiguration().inputs()) {
      Instrument instrument = instruments.get(input.name());
      if (instrument == null) {
        throw new IllegalArgumentException("no instrument for input '" + input.name() + "'");
      }
      int instrumentId = engineInstruments.indexOf(instrument);
      if (instrumentId == Instruments.UNKNOWN) {
        throw new IllegalArgumentException(
            "input '"
                + input.name()
                + "' reads "
                + instrument
                + ", which the engine does not handle");
      }
      deployed.add(new DeployedInput(input, instrument, instrumentId));
    }
    Set<String> unknown = new TreeSet<>(instruments.keySet());
    deployed.forEach(input -> unknown.remove(input.name()));
    if (!unknown.isEmpty()) {
      throw new IllegalArgumentException(
          "instruments given for inputs the model does not declare: " + unknown);
    }
    ModelParameters values =
        ModelParameters.resolve(model.modelConfiguration().parameters(), parameters);
    // Checks that no two inputs read the same window
    DeployedModel deployedModel = new DeployedModel(id, model, deployed, values);
    // Only once everything is valid, so a deployment that fails leaves the model object unused
    switch (model) {
      case Indicator indicator -> {
        indicator.bind(new IndicatorOutput(indicator.modelConfiguration()));
        indicator.configure(values);
      }
      case AlertRule rule -> {
        rule.bind(new Alert());
        rule.configure(values);
      }
    }
    return deployedModel;
  }

  /**
   * Whether two inputs read the same window: same kind of event, instrument and window.
   *
   * @param one an input
   * @param other another input
   * @return {@code true} if the engine would run both on one window
   */
  private static boolean readTheSameWindow(DeployedInput one, DeployedInput other) {
    return one.eventType() == other.eventType()
        && one.instrumentId() == other.instrumentId()
        && one.definition().window().equals(other.definition().window());
  }
}
