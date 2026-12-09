package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.instrument.Instrument;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Where a deployment's outputs come from, as their messages say it: the deployment, with its
 * revision, and the instruments its outputs refer to, the fields of the contracts' {@code
 * IndicatorValue} and {@code Alert} that are the same for every output of a deployment. It never
 * changes while the deployment runs, so the engine builds it once, at startup, and hands it to the
 * publishers with every output. Immutable.
 *
 * @param deployment the deployment and its revision
 * @param instruments the distinct instruments its inputs read, in the order of the first input that
 *     reads each: a model with trades and top of book of one instrument refers to it once, a spread
 *     to its two legs in their order
 */
public record OutputSource(DeploymentId deployment, List<Instrument> instruments) {

  /**
   * Copies the instruments, so the record stays immutable, and checks them.
   *
   * @throws IllegalArgumentException if there are none, or one appears twice
   */
  public OutputSource {
    instruments = List.copyOf(instruments);
    if (instruments.isEmpty()) {
      throw new IllegalArgumentException(deployment + " refers to no instrument");
    }
    if (Set.copyOf(instruments).size() != instruments.size()) {
      throw new IllegalArgumentException(deployment + " lists an instrument twice: " + instruments);
    }
  }

  /**
   * The source of a deployment's outputs. Startup only.
   *
   * @param deployed the deployment
   * @return its id and the distinct instruments of its inputs, in input order
   */
  public static OutputSource of(DeployedModel deployed) {
    Set<Instrument> instruments = new LinkedHashSet<>();
    for (DeployedInput input : deployed.inputs()) {
      instruments.add(input.instrument());
    }
    return new OutputSource(deployed.id(), List.copyOf(instruments));
  }
}
