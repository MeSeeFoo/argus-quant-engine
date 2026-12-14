package com.argus.modelengine.application;

import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentDefinition;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Model;
import com.argus.modelengine.domain.model.ModelCatalog;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns the deployments written in configuration into the deployed models the evaluator runs, each
 * with a model object of its own from the {@link ModelCatalog}. Startup only.
 */
public final class Deployer {

  private static final Logger LOG = LoggerFactory.getLogger(Deployer.class);

  private final ModelCatalog catalog;
  private final Instruments instruments;

  /**
   * Creates the deployer.
   *
   * @param catalog the models a deployment can name
   * @param instruments the instruments the engine handles
   */
  public Deployer(ModelCatalog catalog, Instruments instruments) {
    this.catalog = catalog;
    this.instruments = instruments;
  }

  /**
   * Deploys every definition. If some are not valid it deploys none, and the message lists them
   * all, so they can be fixed at once.
   *
   * @param definitions the deployments, as configuration wrote them
   * @return the deployed models, in the same order
   * @throws IllegalArgumentException if any definition is not valid; what is wrong with each one is
   *     in the message, and its exception is suppressed in this one
   */
  public List<DeployedModel> deploy(List<DeploymentDefinition> definitions) {
    List<DeployedModel> deployed = new ArrayList<>();
    List<IllegalArgumentException> failures = new ArrayList<>();
    for (DeploymentDefinition definition : definitions) {
      try {
        deployed.add(deploy(definition));
      } catch (IllegalArgumentException invalid) {
        failures.add(invalid);
      }
    }
    if (!failures.isEmpty()) {
      throw invalid(failures);
    }
    for (DeployedModel model : deployed) {
      LOG.info(
          "Deployed {}: model {} {} with inputs {} and parameters [{}]",
          model.id(),
          model.model().name(),
          model.model().version(),
          model.inputs().stream().map(input -> input.name() + "=" + input.instrument()).toList(),
          model.parameters());
    }
    return List.copyOf(deployed);
  }

  /**
   * Deploys one definition.
   *
   * @param definition the deployment, as configuration wrote it
   * @return the deployed model
   * @throws IllegalArgumentException if it is not valid, with the deployment in the message
   */
  private DeployedModel deploy(DeploymentDefinition definition) {
    DeploymentId id = new DeploymentId(definition.id());
    Model model;
    Map<String, Instrument> bindings = new HashMap<>();
    Map<String, BigDecimal> values = new HashMap<>();
    try {
      model = catalog.create(definition.model(), definition.version());
      definition.instruments().forEach((input, key) -> bindings.put(input, Instrument.parse(key)));
      definition.parameters().forEach((name, text) -> values.put(name, number(name, text)));
    } catch (IllegalArgumentException invalid) {
      throw new IllegalArgumentException(id + ": " + invalid.getMessage(), invalid);
    }
    try {
      // What it says is not valid already names the deployment
      return DeployedModel.deploy(id, model, bindings, values, instruments);
    } catch (IllegalStateException alreadyDeployed) {
      // The catalogue gave the same model object twice: a bug in its supplier
      throw new IllegalArgumentException(id + ": " + alreadyDeployed.getMessage(), alreadyDeployed);
    }
  }

  /**
   * The value a deployment gives a parameter.
   *
   * @param name the parameter's name
   * @param text the value, as configuration wrote it
   * @return the number
   * @throws IllegalArgumentException if it is blank or not a number, with the parameter in the
   *     message
   */
  private static BigDecimal number(String name, String text) {
    if (text.isBlank()) {
      throw new IllegalArgumentException("parameter '" + name + "' has no value");
    }
    try {
      return new BigDecimal(text.strip());
    } catch (NumberFormatException notANumber) {
      throw new IllegalArgumentException(
          "parameter '" + name + "' is not a number: '" + text + "'", notANumber);
    }
  }

  /**
   * One failure that lists every invalid deployment.
   *
   * @param failures what is wrong with each one, at least one
   * @return the exception to throw
   */
  private static IllegalArgumentException invalid(List<IllegalArgumentException> failures) {
    StringBuilder message = new StringBuilder("invalid deployments: ").append(failures.size());
    for (IllegalArgumentException failure : failures) {
      message.append("\n  ").append(failure.getMessage());
    }
    IllegalArgumentException all = new IllegalArgumentException(message.toString());
    failures.forEach(all::addSuppressed);
    return all;
  }
}
