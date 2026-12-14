package com.argus.modelengine.application.port.out;

import com.argus.modelengine.domain.model.IndicatorOutput;

/** Where the values the engine computes leave it: one implementation per transport (#113, #114). */
public interface IndicatorPublisher extends ModelOutputPublisher<IndicatorOutput> {}
