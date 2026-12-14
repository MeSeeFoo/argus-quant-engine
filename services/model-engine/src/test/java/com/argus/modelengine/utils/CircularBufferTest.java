package com.argus.modelengine.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class CircularBufferTest {

  @Test
  void keepsCopiesOldestFirst() {
    CircularBuffer<Box> buffer = buffer(3);
    Box reused = new Box();

    buffer.add(reused.set(1));
    buffer.add(reused.set(2));
    reused.set(99);

    assertThat(buffer.size()).isEqualTo(2);
    assertThat(buffer.oldest()).as("a copy, not the object added").isNotSameAs(reused);
    assertThat(buffer.oldest().value).isEqualTo(1);
    buffer.removeOldest();
    assertThat(buffer.oldest().value).isEqualTo(2);
  }

  @Test
  void overwritesTheOldestWhenFullAndWrapsAround() {
    CircularBuffer<Box> buffer = buffer(2);
    Box box = new Box();

    assertThat(buffer.add(box.set(1))).isFalse();
    assertThat(buffer.add(box.set(2))).isFalse();
    assertThat(buffer.add(box.set(3))).as("full: the oldest is overwritten").isTrue();

    assertThat(buffer.size()).isEqualTo(2);
    assertThat(buffer.oldest().value).isEqualTo(2);
    buffer.removeOldest();
    buffer.add(box.set(4));
    assertThat(buffer.oldest().value).isEqualTo(3);
    buffer.removeOldest();
    assertThat(buffer.oldest().value).isEqualTo(4);
  }

  @Test
  void reusesItsSlotsInPlace() {
    CircularBuffer<Box> buffer = buffer(1);
    Box box = new Box();

    buffer.add(box.set(1));
    Box slot = buffer.oldest();
    buffer.removeOldest();
    buffer.add(box.set(2));

    assertThat(buffer.oldest()).as("the same slot, overwritten").isSameAs(slot);
    assertThat(buffer.oldest().value).isEqualTo(2);
  }

  @Test
  void hasNothingToReadOrRemoveWhenEmpty() {
    CircularBuffer<Box> buffer = buffer(1);

    assertThat(buffer.isEmpty()).isTrue();
    assertThatThrownBy(buffer::oldest).isInstanceOf(NoSuchElementException.class);
    assertThatThrownBy(buffer::removeOldest).isInstanceOf(NoSuchElementException.class);
  }

  @Test
  void needsRoomForAtLeastOneElement() {
    assertThatThrownBy(() -> buffer(0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least 1");
  }

  private static CircularBuffer<Box> buffer(int capacity) {
    return new CircularBuffer<>(capacity, Box::new, (slot, box) -> slot.value = box.value);
  }

  /** A reused, mutable element, as the engine's outputs are. */
  private static final class Box {

    int value = 0;

    Box set(int newValue) {
      value = newValue;
      return this;
    }
  }
}
