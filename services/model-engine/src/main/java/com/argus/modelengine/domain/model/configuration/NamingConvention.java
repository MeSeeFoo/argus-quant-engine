package com.argus.modelengine.domain.model.configuration;

/**
 * The style of every name a model declares, for its inputs, outputs and parameters: a lowercase
 * letter, then lowercase letters, digits or underscores (PEP 8 style, as in the Python SDK).
 * Checked once, when the model is registered.
 */
final class NamingConvention {

  /** Not instantiable: it only holds the check. */
  private NamingConvention() {}

  /**
   * Checks a name. Startup only.
   *
   * @param kind what the name is for, such as {@code "input"} or {@code "output"}, for the message
   * @param name the name
   * @throws IllegalArgumentException if the name does not follow the style
   */
  static void check(String kind, String name) {
    boolean valid = !name.isEmpty() && name.charAt(0) >= 'a' && name.charAt(0) <= 'z';
    for (int i = 1; valid && i < name.length(); i++) {
      char c = name.charAt(i);
      valid = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
    }
    if (!valid) {
      throw new IllegalArgumentException(
          kind
              + " name must be a lowercase letter, then lowercase letters, digits or underscores: '"
              + name
              + "'");
    }
  }
}
