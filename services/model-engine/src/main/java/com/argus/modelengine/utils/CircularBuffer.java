package com.argus.modelengine.utils;

import java.util.NoSuchElementException;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * A bounded queue, oldest first, that keeps copies of what it is given in slots allocated once:
 * adding copies an element into a slot, and when the buffer is full, into the oldest one, which is
 * lost. Adding, reading and removing allocate nothing.
 *
 * <p>For reused objects, which change after they are handed over, so a reference would not keep
 * them. Queues from libraries keep references and drop the evicted one, so its slot could not be
 * reused without allocating.
 *
 * <p>One array and two indices: the oldest element, and how many there are. The slot after the
 * newest is always the free one, so slots are reused in place. Not thread-safe.
 *
 * @param <E> the kind of element
 */
public final class CircularBuffer<E> {

  private final E[] slots;
  // Overwrites a slot (first) with an element (second)
  private final BiConsumer<E, E> copy;

  private int oldest = 0;
  private int size = 0;

  /**
   * Allocates every slot, empty. Startup only.
   *
   * @param capacity how many elements it keeps at most, at least 1
   * @param newSlot creates one slot
   * @param copy overwrites a slot (first) with an element (second)
   * @throws IllegalArgumentException if the capacity is below 1
   */
  @SuppressWarnings("unchecked") // Only E values are ever stored in the slots
  public CircularBuffer(int capacity, Supplier<E> newSlot, BiConsumer<E, E> copy) {
    if (capacity < 1) {
      throw new IllegalArgumentException("capacity must be at least 1, was " + capacity);
    }
    this.slots = (E[]) new Object[capacity];
    for (int i = 0; i < capacity; i++) {
      slots[i] = newSlot.get();
    }
    this.copy = copy;
  }

  /**
   * Copies an element after the newest. When full, it overwrites the oldest, which is lost.
   * Allocation-free.
   *
   * @param element the element, which may change afterwards: the buffer keeps a copy
   * @return {@code true} if the oldest was overwritten to make room
   */
  public boolean add(E element) {
    boolean full = size == slots.length;
    if (full) {
      removeOldest();
    }
    copy.accept(slots[(oldest + size) % slots.length], element);
    size++;
    return full;
  }

  /**
   * The oldest element.
   *
   * @return its copy, valid until it is removed, or overwritten when the buffer is full
   * @throws NoSuchElementException if the buffer is empty
   */
  public E oldest() {
    if (size == 0) {
      throw new NoSuchElementException("the buffer is empty");
    }
    return slots[oldest];
  }

  /**
   * Removes the oldest element: its slot is free again. Allocation-free.
   *
   * @throws NoSuchElementException if the buffer is empty
   */
  public void removeOldest() {
    if (size == 0) {
      throw new NoSuchElementException("the buffer is empty");
    }
    oldest = (oldest + 1) % slots.length;
    size--;
  }

  /**
   * Whether it holds no element.
   *
   * @return {@code true} if empty
   */
  public boolean isEmpty() {
    return size == 0;
  }

  /**
   * How many elements it holds.
   *
   * @return the count
   */
  public int size() {
    return size;
  }
}
