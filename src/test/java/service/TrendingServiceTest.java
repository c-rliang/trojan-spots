package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Unit tests for picking the trending spots with a PriorityQueue. No database needed.
class TrendingServiceTest {

	private static TrendingService.Activity a(int id, int recent, long latest) {
		return new TrendingService.Activity(id, recent, latest);
	}

	private static List<Integer> ids(List<TrendingService.Activity> list) {
		List<Integer> ids = new ArrayList<>();
		for (TrendingService.Activity x : list) {
			ids.add(x.getLocationID());
		}
		return ids;
	}

	@Test
	@DisplayName("Keeps the k spots with the most recent reviews, best first")
	void keepsTopK() {
		List<TrendingService.Activity> activity = Arrays.asList(
				a(1, 2, 100), a(2, 5, 100), a(3, 1, 100), a(4, 4, 100), a(5, 3, 100));
		assertEquals(Arrays.asList(2, 4, 5), ids(TrendingService.topK(activity, 3, 1)));
	}

	@Test
	@DisplayName("Ties go to the spot reviewed most recently, then the lower ID")
	void breaksTies() {
		List<TrendingService.Activity> activity = Arrays.asList(
				a(7, 2, 100), a(3, 2, 300), a(5, 2, 300), a(9, 2, 200));
		assertEquals(Arrays.asList(3, 5, 9), ids(TrendingService.topK(activity, 3, 1)));
	}

	@Test
	@DisplayName("Spots under the minimum don't trend, and fewer than k is fine")
	void respectsMinimum() {
		List<TrendingService.Activity> activity = Arrays.asList(a(1, 1, 100), a(2, 3, 100), a(3, 2, 100));
		assertEquals(Arrays.asList(2, 3), ids(TrendingService.topK(activity, 3, 2)));
		assertTrue(TrendingService.topK(new ArrayList<>(), 3, 1).isEmpty());
		assertTrue(TrendingService.topK(activity, 0, 1).isEmpty());
	}

	@Test
	@DisplayName("Matches sorting everything and taking the first k, on random data")
	void matchesFullSort() {
		Random random = new Random(201);
		for (int round = 0; round < 200; round++) {
			List<TrendingService.Activity> activity = new ArrayList<>();
			int n = random.nextInt(30);
			for (int id = 1; id <= n; id++) {
				activity.add(a(id, random.nextInt(6), random.nextInt(5)));
			}
			int k = 1 + random.nextInt(5);

			List<TrendingService.Activity> expected = new ArrayList<>();
			for (TrendingService.Activity x : activity) {
				if (x.getRecentReviews() >= 1) {
					expected.add(x);
				}
			}
			expected.sort(TrendingService.BEST_FIRST);
			expected = expected.subList(0, Math.min(k, expected.size()));

			assertEquals(ids(expected), ids(TrendingService.topK(activity, k, 1)));
		}
	}
}
