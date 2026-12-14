package com.argus.modelengine.testmodel;

import com.argus.modelengine.domain.model.Model;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;

/**
 * Adds the test models to the engine's catalogue, until the built-in models of story 2.4 exist. Not
 * a {@code @Configuration}: the engine's component scan would find it and add them to every test
 * that starts the whole engine. Whoever wants them registers this class.
 */
public class TestModels {

  /**
   * The model that runs on every top-of-book update.
   *
   * @return what creates it
   */
  @Bean
  Supplier<Model> midPrice() {
    return MidPrice::new;
  }

  /**
   * The model that runs once per slice of trades.
   *
   * @return what creates it
   */
  @Bean
  Supplier<Model> sliceVolume() {
    return SliceVolume::new;
  }
}
