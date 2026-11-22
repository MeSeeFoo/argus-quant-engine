package com.argus.modelengine.application.port.out;

import com.argus.modelengine.domain.model.Alert;

/** Where the alerts the engine raises leave it: one implementation per transport (#113, #114). */
public interface AlertPublisher extends ModelOutputPublisher<Alert> {

  /**
   * Publishes an alert an {@code AlertRule} raised. Evaluator thread: it must not block.
   *
   * @param alert the alert, valid only during this call
   */
  void publish(Alert alert) throws RuntimeException;
}
