package com.argus.modelengine.domain.model;

import java.util.regex.Pattern;

/**
 * The format of a {@linkplain Model#version model's version}: {@code MAJOR.MINOR.PATCH}, three
 * numbers without leading zeros, so each version is written in only one way. No suffixes, such as
 * {@code -SNAPSHOT}: a deployed version always names one exact code.
 */
final class VersionFormat {

  private static final String NUMBER = "(0|[1-9][0-9]*)";
  private static final Pattern FORMAT = Pattern.compile(NUMBER + "\\." + NUMBER + "\\." + NUMBER);

  /** Not instantiable: it only holds the check. */
  private VersionFormat() {}

  /**
   * Checks a model's version. Startup only.
   *
   * @param model the model's name, for the message
   * @param version its version
   * @throws IllegalArgumentException if the version does not follow the format
   */
  static void check(String model, String version) {
    if (!FORMAT.matcher(version).matches()) {
      throw new IllegalArgumentException(
          "model '"
              + model
              + "' has version '"
              + version
              + "': it must be MAJOR.MINOR.PATCH, such as 1.4.2");
    }
  }
}
