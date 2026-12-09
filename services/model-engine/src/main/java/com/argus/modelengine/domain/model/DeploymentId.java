package com.argus.modelengine.domain.model;

/**
 * Which deployment, and which version of it (ADR 0014): the id stays for the deployment's whole
 * life, and the revision goes up each time its model version or its parameters change. Every output
 * carries both, as {@code deploymentId} and {@code deploymentRevision}, so any output can be traced
 * to the exact code and parameters that produced it; the id is also the Kafka key of the outputs
 * and of the deployments topic (ADR 0016). Immutable.
 *
 * @param id the deployment's id, unique in the engine, at least 1: the contracts' {@code int64}
 * @param revision its revision, at least 1: the contracts' {@code uint32}, of which an {@code int}
 *     holds far more revisions than a deployment will ever have
 */
public record DeploymentId(long id, int revision) {

  /**
   * Checks both, once, when the deployment is created.
   *
   * @throws IllegalArgumentException if the id or the revision is below 1
   */
  public DeploymentId {
    if (id < 1) {
      throw new IllegalArgumentException("a deployment id must be at least 1, was " + id);
    }
    if (revision < 1) {
      throw new IllegalArgumentException(
          "the revision of deployment " + id + " must be at least 1, was " + revision);
    }
  }

  /**
   * The deployment as people read it, for the logs.
   *
   * @return it, such as {@code deployment 42 (revision 3)}
   */
  @Override
  public String toString() {
    return "deployment " + id + " (revision " + revision + ")";
  }
}
