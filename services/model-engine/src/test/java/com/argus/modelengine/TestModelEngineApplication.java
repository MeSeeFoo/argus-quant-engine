package com.argus.modelengine;

import com.argus.modelengine.testmodel.TestModels;
import org.springframework.boot.SpringApplication;

/**
 * The real engine with the test models in its catalogue and the deployments of {@code
 * application-test-models.yml}. Started with {@code ./mvnw -pl services/model-engine
 * spring-boot:test-run}.
 */
public final class TestModelEngineApplication {

  private TestModelEngineApplication() {}

  /**
   * Starts the engine.
   *
   * @param args Spring Boot's command-line arguments
   */
  public static void main(String[] args) {
    start(args);
  }

  /**
   * Starts the engine and gives access to it, so a test can also stop it.
   *
   * @param args Spring Boot's command-line arguments
   * @return the running engine
   */
  static SpringApplication.Running start(String... args) {
    return SpringApplication.from(ModelEngineApplication::main)
        .with(TestModels.class)
        .withAdditionalProfiles("test-models")
        .run(args);
  }
}
