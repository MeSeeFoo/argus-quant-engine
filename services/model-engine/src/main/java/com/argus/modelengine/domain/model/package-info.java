/**
 * Models and their deployments (ADR 0014, ADR 0029): the {@link
 * com.argus.modelengine.domain.model.Model} contract, with its two kinds {@link
 * com.argus.modelengine.domain.model.Indicator} and {@link
 * com.argus.modelengine.domain.model.AlertRule}; the {@link
 * com.argus.modelengine.domain.model.ModelInputs} they read and the outputs they fill, which the
 * engine allocates once per deployment; the {@link com.argus.modelengine.domain.model.AlertArming}
 * that raises a rule's alert; and a {@link com.argus.modelengine.domain.model.DeployedModel}, a
 * model whose inputs are bound to instruments. What a model declares is in the {@code
 * configuration} subpackage.
 *
 * <p>The outputs and the deployment that creates them share this package on purpose: their
 * constructors are package-private, so models cannot create their own outputs.
 */
package com.argus.modelengine.domain.model;
