package com.argus.modelengine.application.port.out;

import com.argus.modelengine.domain.model.Alert;

/** Where the alerts the engine raises leave it: one implementation per transport (#113, #114). */
public interface AlertPublisher extends ModelOutputPublisher<Alert> {}
