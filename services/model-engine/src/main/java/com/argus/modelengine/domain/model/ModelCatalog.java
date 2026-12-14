package com.argus.modelengine.domain.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The models a deployment can name, each by its exact name and version, so several versions of a
 * model can run side by side. A model object serves one deployment, so the catalogue holds how to
 * create each model, not the model. Startup only.
 */
public final class ModelCatalog {

  // Name, then version, in the order they were given
  private final Map<String, Map<String, Supplier<? extends Model>>> models = new LinkedHashMap<>();

  /**
   * Creates each model once, to read its name and version, and checks them.
   *
   * @param factories how to create each model: a new, undeployed object every time
   * @throws IllegalArgumentException if a version is not {@code MAJOR.MINOR.PATCH}, or two models
   *     have the same name and version
   */
  public ModelCatalog(List<? extends Supplier<? extends Model>> factories) {
    for (Supplier<? extends Model> factory : factories) {
      Model model = factory.get();
      VersionFormat.check(model.name(), model.version());
      Map<String, Supplier<? extends Model>> versions =
          models.computeIfAbsent(model.name(), name -> new LinkedHashMap<>());
      if (versions.putIfAbsent(model.version(), factory) != null) {
        throw new IllegalArgumentException(
            "two models are named '" + model.name() + "' with version " + model.version());
      }
    }
  }

  /**
   * Creates a model for one deployment.
   *
   * @param name the model's name
   * @param version its exact version
   * @return a new, undeployed model
   * @throws IllegalArgumentException if there is no such model, or not in that version
   */
  public Model create(String name, String version) {
    Map<String, Supplier<? extends Model>> versions = models.get(name);
    if (versions == null) {
      throw new IllegalArgumentException("unknown model '" + name + "'; known: " + models.keySet());
    }
    Supplier<? extends Model> factory = versions.get(version);
    if (factory == null) {
      throw new IllegalArgumentException(
          "model '" + name + "' has no version '" + version + "'; available: " + versions.keySet());
    }
    return factory.get();
  }
}
