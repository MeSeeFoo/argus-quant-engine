/**
 * Generic building blocks that any layer may use, such as {@link
 * com.argus.modelengine.utils.CircularBuffer}. Not a layer of ADR 0009, so ArchUnit does not police
 * it: what lives here is pure Java, with no framework and no type of the engine, and nothing here
 * depends on the rest of the service. A class used by a second service moves to a library in {@code
 * libs/}.
 */
package com.argus.modelengine.utils;
