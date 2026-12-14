package com.argus.modelengine;

import static org.assertj.core.api.Assertions.assertThat;

import com.argus.agent.AgentLifecycle;
import io.aeron.Aeron;
import io.aeron.driver.MediaDriver;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

@ExtendWith(OutputCaptureExtension.class)
class ModelEngineApplicationTest {

  /** Started by hand, not with {@code @SpringBootTest}, so the test can also close it. */
  @Test
  void startsHealthyAndStopsCleanly() throws Exception {
    ConfigurableApplicationContext context =
        SpringApplication.run(ModelEngineApplication.class, "--server.port=0");
    AgentLifecycle agent = context.getBean("evaluatorAgent", AgentLifecycle.class);
    Aeron aeron = context.getBean(Aeron.class);
    Path driverDirectory = Path.of(context.getBean(MediaDriver.class).aeronDirectoryName());

    try {
      assertThat(agent.isRunning()).isTrue();
      assertThat(aeron.isClosed()).isFalse();
      assertThat(driverDirectory).exists();

      String port = context.getEnvironment().getRequiredProperty("local.server.port");
      HttpResponse<String> health = get(port, "/actuator/health");
      assertThat(health.statusCode()).isEqualTo(200);
      assertThat(health.body()).contains("\"status\":\"UP\"");
      assertThat(get(port, "/actuator/metrics").body())
          .contains(
              "argus.engine.publisher.sessions",
              "argus.engine.messages.missed",
              "argus.engine.messages.rejected",
              "argus.engine.events.duplicated",
              "argus.engine.events.dropped",
              "argus.engine.evaluations.failed",
              "argus.engine.outputs.produced",
              "argus.engine.outputs.dropped",
              "argus.engine.publishers.failed");
    } finally {
      context.close();
    }

    assertThat(agent.isRunning()).isFalse();
    assertThat(aeron.isClosed()).isTrue();
    assertThat(driverDirectory).doesNotExist();
  }

  /** What {@code spring-boot:test-run} starts: the same engine, with something to deploy. */
  @Test
  void startsWithTheTestModelsDeployed(CapturedOutput output) {
    try (ConfigurableApplicationContext context =
        TestModelEngineApplication.start("--server.port=0").getApplicationContext()) {
      assertThat(context.getBean("evaluatorAgent", AgentLifecycle.class).isRunning()).isTrue();
      assertThat(output)
          .contains("Deployed deployment 1: model mid-price 1.0.0")
          .contains("Deployed deployment 2: model slice-volume 1.0.0")
          .contains("Evaluating 2 deployed models, with 2 windows");
    }
  }

  private static HttpResponse<String> get(String port, String path) throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(
          HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }
}
