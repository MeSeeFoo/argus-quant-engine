package com.argus.modelengine.domain.model;

import com.argus.modelengine.utils.CircularBuffer;

/**
 * Where the engine gets copies of a deployment's outputs, which it keeps to publish again: outputs
 * are reused objects, so a reference would not keep them. Only this package can create and copy
 * outputs, so models cannot; this is the engine's only way to do it.
 */
public final class OutputCopies {

  private OutputCopies() {}

  /**
   * A buffer of copies of a deployment's output, its slots allocated now. Startup only.
   *
   * @param output the deployment's output, which says the kind and, for an indicator, its values
   * @param capacity how many copies it keeps at most, at least 1
   * @param <O> the kind of output
   * @return the empty buffer
   * @throws IllegalArgumentException if the capacity is below 1
   */
  @SuppressWarnings("unchecked") // Each case creates the buffer of the output's own kind
  public static <O extends ModelOutput> CircularBuffer<O> circularBufferFor(
      O output, int capacity) {
    return switch (output) {
      case IndicatorOutput values ->
          (CircularBuffer<O>)
              new CircularBuffer<>(capacity, values::emptyCopy, IndicatorOutput::copyFrom);
      case Alert alert ->
          (CircularBuffer<O>) new CircularBuffer<>(capacity, Alert::new, Alert::copyFrom);
    };
  }
}
