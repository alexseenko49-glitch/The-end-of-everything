package com.theendofeverything;

import com.theendofeverything.blackhole.BoundedBlockQueue;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoundedBlockQueueTest {
	@Test
	void capacityNeverExceeded() {
		BoundedBlockQueue q = new BoundedBlockQueue(64);
		Random r = new Random(42);
		for (int i = 0; i < 10_000; i++) {
			q.offer(r.nextLong());
			assertTrue(q.size() <= 64);
			if (i % 7 == 0 && !q.isEmpty()) {
				q.poll();
			}
		}
		assertTrue(q.isFull() || q.size() <= 64);
	}

	@Test
	void deduplicates() {
		BoundedBlockQueue q = new BoundedBlockQueue(10);
		assertTrue(q.offer(5L));
		assertFalse(q.offer(5L));
		assertEquals(1, q.size());
		assertEquals(5L, q.poll());
		assertTrue(q.offer(5L), "can be re-queued after it was processed");
	}

	@Test
	void fifoOrderAndRemaining() {
		BoundedBlockQueue q = new BoundedBlockQueue(3);
		q.offer(1);
		q.offer(2);
		q.offer(3);
		assertFalse(q.offer(4), "full");
		assertEquals(0, q.remaining());
		assertEquals(1, q.poll());
		assertEquals(2, q.poll());
		assertEquals(2, q.remaining());
		assertEquals(3, q.poll());
		assertTrue(q.isEmpty());
		q.offer(9);
		q.clear();
		assertTrue(q.isEmpty());
		assertFalse(q.contains(9));
	}

	@Test
	void rejectsInvalidCapacity() {
		assertThrows(IllegalArgumentException.class, () -> new BoundedBlockQueue(0));
	}
}
