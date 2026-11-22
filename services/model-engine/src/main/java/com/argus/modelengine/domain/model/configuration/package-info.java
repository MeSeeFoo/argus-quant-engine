/**
 * What a model declares about itself (ADR 0014, ADR 0029): the {@link
 * com.argus.modelengine.domain.model.configuration.IndicatorConfiguration} of an indicator or the
 * {@link com.argus.modelengine.domain.model.configuration.AlertRuleConfiguration} of an alert rule,
 * with their inputs and outputs. Plain data, read once when a model is registered, so the engine
 * and the UI can read it without running the model's code. It depends on nothing in the models' own
 * package, which depends on it.
 */
package com.argus.modelengine.domain.model.configuration;
