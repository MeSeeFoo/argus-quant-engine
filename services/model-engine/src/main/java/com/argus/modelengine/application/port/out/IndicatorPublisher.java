package com.argus.modelengine.application.port.out;

import com.argus.modelengine.domain.model.IndicatorOutput;

/** Where the values the engine computes leave it: one implementation per transport (#113, #114). */
public interface IndicatorPublisher extends ModelOutputPublisher<IndicatorOutput> {

  /**
   * Publishes the values an {@code Indicator} computed. Evaluator thread: it must not block.
   *
   * @param indicatorOutput the values, valid only during this call
   */
  void publish(IndicatorOutput indicatorOutput) throws RuntimeException;
}
