package com.argus.modelengine.domain.model;

import java.math.BigDecimal;
import java.util.Map;

/**
 * What defines a deployment, as plain data: which model it runs, on which instruments and with
 * which parameters. The same wherever it comes from, configuration now and the deployments topic
 * later (ADR 0012). Nothing in it is checked yet: that happens when it becomes a {@link
 * DeployedModel}. Immutable.
 *
 * @param id the deployment's id
 * @param model the name of the model it runs
 * @param version the exact version of that model
 * @param instruments the instrument of each input, as {@code VENUE:SYMBOL}, by input name
 * @param parameters the values it sets, by parameter name; one left out takes its default
 */
public record DeploymentDefinition(
    long id,
    String model,
    String version,
    Map<String, String> instruments,
    Map<String, BigDecimal> parameters) {

  /** Copies the maps, so the record stays immutable. */
  public DeploymentDefinition {
    instruments = Map.copyOf(instruments);
    parameters = Map.copyOf(parameters);
  }
}
