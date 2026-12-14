package com.argus.modelengine.domain.model;

/**
 * Which deployment. A deployment never changes: another model version, other instruments or other
 * parameters are another deployment, with another id (ADR 0032). So the id alone, which every
 * output carries as {@code deploymentId}, traces it to the exact code and parameters that produced
 * it. It is also the Kafka key of the outputs and of the deployments topic (ADR 0016). Immutable.
 *
 * @param id the deployment's id, unique in the engine, at least 1 and never reused: the contracts'
 *     {@code int64}
 */
public record DeploymentId(long id) {

  /**
   * Checks the id, once, when the deployment is created.
   *
   * @throws IllegalArgumentException if the id is below 1
   */
  public DeploymentId {
    if (id < 1) {
      throw new IllegalArgumentException("a deployment id must be at least 1, was " + id);
    }
  }

  /**
   * The deployment as people read it, for the logs.
   *
   * @return it, such as {@code deployment 42}
   */
  @Override
  public String toString() {
    return "deployment " + id;
  }
}
