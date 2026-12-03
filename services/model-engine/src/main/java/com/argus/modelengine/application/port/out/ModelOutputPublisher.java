package com.argus.modelengine.application.port.out;

import com.argus.modelengine.domain.model.ModelOutput;

/**
 * Where one kind of output leaves the engine: one implementation per transport (#113, #114).
 *
 * <p>Called on the evaluator thread, so it must not block. Each implementation counts and logs its
 * own failures, since only it knows why it failed, and reports them by returning {@code false},
 * never by throwing: the {@code PublisherService} then follows the model's {@code
 * OutputPublishFailPolicy}.
 *
 * @param <O> the kind of output it publishes
 */
public interface ModelOutputPublisher<O extends ModelOutput> {

  /**
   * Publishes an output. Evaluator thread: it must not block.
   *
   * @param output the output, valid only during this call: a transport that needs it later copies
   *     it
   * @return {@code true} if it was published; {@code false} if it could not be now, whatever the
   *     reason
   */
  boolean publish(O output);
}
