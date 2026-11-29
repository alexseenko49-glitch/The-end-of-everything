package com.theendofeverything.blackhole;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * FIFO queue of packed block positions with a hard capacity and de-duplication.
 *
 * <p>The black hole and corruption systems generate candidate positions incrementally and
 * push them here; each server tick at most {@code blocksPerTick} entries are popped. Offers
 * beyond {@link #capacity()} are rejected, so memory use is bounded no matter how large
 * the radius gets.</p>
 */
public final class BoundedBlockQueue {
	private final int capacity;
	private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
	private final LongOpenHashSet members = new LongOpenHashSet();

	public BoundedBlockQueue(int capacity) {
		if (capacity <= 0) {
			throw new IllegalArgumentException("capacity must be positive");
		}
		this.capacity = capacity;
	}

	/** @return true if the position was added (false when full or already queued) */
	public boolean offer(long packedPos) {
		if (queue.size() >= capacity || members.contains(packedPos)) {
			return false;
		}
		members.add(packedPos);
		queue.enqueue(packedPos);
		return true;
	}

	/** Pops the oldest entry. Callers must check {@link #isEmpty()} first. */
	public long poll() {
		long value = queue.dequeueLong();
		members.remove(value);
		return value;
	}

	public boolean contains(long packedPos) {
		return members.contains(packedPos);
	}

	public int size() {
		return queue.size();
	}

	public int capacity() {
		return capacity;
	}

	public int remaining() {
		return capacity - queue.size();
	}

	public boolean isEmpty() {
		return queue.isEmpty();
	}

	public boolean isFull() {
		return queue.size() >= capacity;
	}

	public void clear() {
		queue.clear();
		members.clear();
	}
}
