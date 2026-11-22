package com.argus.modelengine.application.port.out;

import com.argus.modelengine.domain.model.ModelOutput;

public interface ModelOutputPublisher<T extends ModelOutput> {
  boolean publish(T modelOutput) throws RuntimeException;
}
