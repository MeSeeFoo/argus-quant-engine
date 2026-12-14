package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.marketdata.Decimal64;
import com.argus.modelengine.domain.model.configuration.ParameterDefinition;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The values of a deployment's parameters, one for each parameter its model declares: the one the
 * deployment set, or the default. Checked against the declared ranges when the model is deployed,
 * so a model never sees a value outside them (ADR 0025).
 *
 * <p>A model reads them once, in {@code configure}, and keeps what it needs in its own fields:
 * looking a value up by name is for startup, not for every event. Created by {@link
 * DeployedModel#deploy}; immutable.
 */
public final class ModelParameters {

  private final List<ParameterDefinition> definitions;
  // In declaration order: the number itself, or the Decimal64 mantissa
  private final long[] values;

  /**
   * Holds resolved values. Only {@link #resolve} calls it.
   *
   * @param definitions what the model declares, in declaration order
   * @param values one per definition, already checked
   */
  private ModelParameters(List<ParameterDefinition> definitions, long[] values) {
    this.definitions = definitions;
    this.values = values;
  }

  /**
   * The value of a whole-number parameter.
   *
   * @param name the parameter's name, as the model declared it
   * @return its value
   * @throws IllegalArgumentException if the model declares no such parameter, or it is a decimal
   */
  public long integer(String name) {
    return values[indexOf(name, ParameterDefinition.Type.INTEGER)];
  }

  /**
   * The value of a decimal parameter, as an exact {@code Decimal64} mantissa, at a scale of 10⁻⁸:
   * what the hot path computes with.
   *
   * @param name the parameter's name, as the model declared it
   * @return its mantissa
   * @throws IllegalArgumentException if the model declares no such parameter, or it is an integer
   */
  public long decimalMantissa(String name) {
    return values[indexOf(name, ParameterDefinition.Type.DECIMAL)];
  }

  /**
   * The value of a decimal parameter, for models that compute with {@code BigDecimal}. Allocates.
   *
   * @param name the parameter's name, as the model declared it
   * @return its value
   * @throws IllegalArgumentException if the model declares no such parameter, or it is an integer
   */
  public BigDecimal decimal(String name) {
    return Decimal64.toBigDecimal(decimalMantissa(name)).stripTrailingZeros();
  }

  /**
   * The values, as people write them, for the logs.
   *
   * @return them, such as {@code period=20, limit=100.5}
   */
  @Override
  public String toString() {
    List<String> written = new ArrayList<>();
    for (int i = 0; i < values.length; i++) {
      ParameterDefinition definition = definitions.get(i);
      written.add(definition.name() + "=" + definition.type().format(values[i]));
    }
    return String.join(", ", written);
  }

  /**
   * Resolves a deployment's parameters: the value it gave for each one the model declares, checked
   * against its type and range, or the default when it gave none. Startup only.
   *
   * @param declared what the model declares
   * @param given the deployment's values, by parameter name
   * @return the values
   * @throws IllegalArgumentException if a name is not a parameter of the model, or a value is not
   *     of its parameter's type or is outside its range
   */
  static ModelParameters resolve(
      List<ParameterDefinition> declared, Map<String, BigDecimal> given) {
    Set<String> unknown = new HashSet<>(given.keySet());
    long[] values = new long[declared.size()];
    for (int i = 0; i < values.length; i++) {
      ParameterDefinition definition = declared.get(i);
      BigDecimal value = given.get(definition.name());
      values[i] = value == null ? definition.defaultValue() : definition.valueOf(value);
      unknown.remove(definition.name());
    }
    if (!unknown.isEmpty()) {
      throw new IllegalArgumentException(
          "values given for parameters the model does not declare: " + unknown);
    }
    return new ModelParameters(declared, values);
  }

  /**
   * The position of a parameter of a given type. A linear scan: a model has a handful of
   * parameters, and reads them once.
   *
   * @param name the parameter's name
   * @param type the type the model reads it as
   * @return its position
   * @throws IllegalArgumentException if there is no such parameter, or it is of the other type
   */
  private int indexOf(String name, ParameterDefinition.Type type) {
    for (int i = 0; i < definitions.size(); i++) {
      ParameterDefinition definition = definitions.get(i);
      if (definition.name().equals(name)) {
        if (definition.type() != type) {
          throw new IllegalArgumentException(
              "parameter '" + name + "' is " + definition.type() + ", not " + type);
        }
        return i;
      }
    }
    throw new IllegalArgumentException("the model declares no parameter '" + name + "'");
  }
}
