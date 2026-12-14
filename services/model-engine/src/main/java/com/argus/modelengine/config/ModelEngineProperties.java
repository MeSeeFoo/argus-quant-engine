package com.argus.modelengine.config;

import com.argus.modelengine.application.BackpressureStrategy;
import com.argus.modelengine.domain.model.DeploymentDefinition;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What the engine does, whatever its adapters (ADR 0009).
 *
 * @param instruments the instruments the engine handles, as {@code VENUE:SYMBOL}, until the
 *     instrument catalogue arrives (ADR 0023)
 * @param ringSize slots of the Disruptor ring between the reader and the evaluator, a power of two
 *     (ADR 0029)
 * @param backpressure what the engine drops when that ring is full (ADR 0029)
 * @param outputRetryBufferSize how many outputs each deployment keeps per publisher, to publish
 *     them again, when its model retries what it fails to publish
 * @param deployments the models it runs, until deployments arrive through their topic (ADR 0012);
 *     none by default
 */
@ConfigurationProperties("argus.model-engine")
public record ModelEngineProperties(
    List<String> instruments,
    int ringSize,
    BackpressureStrategy backpressure,
    int outputRetryBufferSize,
    @DefaultValue List<Deployment> deployments) {

  /**
   * The deployments, as the application reads them.
   *
   * @return one definition per deployment, in configuration order, not checked yet
   */
  List<DeploymentDefinition> deploymentDefinitions() {
    return deployments.stream().map(Deployment::definition).toList();
  }

  /**
   * One deployment. What is left out is empty, so the deployer reports it with everything else that
   * is wrong instead of the binding failing on its own.
   *
   * @param id its id, unique in the engine and never reused: changing anything else here is a new
   *     deployment, with a new id (ADR 0032)
   * @param model the name of the model it runs
   * @param version the exact version of that model
   * @param instruments the instrument of each input, as {@code VENUE:SYMBOL}, by input name
   * @param parameters the values it sets, by parameter name; one left out takes its default. As
   *     text: bound as numbers, one left blank would disappear and take its default in silence
   */
  public record Deployment(
      long id,
      @DefaultValue("") String model,
      @DefaultValue("") String version,
      @DefaultValue Map<String, String> instruments,
      @DefaultValue Map<String, String> parameters) {

    /**
     * The deployment, as the application reads it.
     *
     * @return its definition
     */
    private DeploymentDefinition definition() {
      return new DeploymentDefinition(id, model, version, instruments, parameters);
    }
  }
}
