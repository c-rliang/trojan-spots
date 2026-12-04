package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import model.Location;

// Unit tests for the Surprise Me weighted random sampling. No database needed.
class RankingServiceTest {

	private static final double EPS = 1e-9;

	@Test
	@DisplayName("A spot with no reviews counts as the neutral rating")
	void unratedSpotUsesNeutralRating() {
		Location loc = new Location();
		loc.setAverageRating(0);
		loc.setReviewCount(0);
		assertEquals(RankingService.UNRATED_RATING, RankingService.rating(loc), EPS);

		loc.setAverageRating(4.5);
		loc.setReviewCount(2);
		assertEquals(4.5, RankingService.rating(loc), EPS);
	}

	@Test
	@DisplayName("Softmax probabilities add up to 1 and follow the ratings")
	void probabilitiesSumToOne() {
		double[] p = RankingService.probabilities(new double[] { 4.5, 3.5, 2.5 }, 1.0);
		assertEquals(1.0, p[0] + p[1] + p[2], EPS);
		assertTrue(p[0] > p[1] && p[1] > p[2]);
		// One star better is e times as likely at temperature 1
		assertEquals(Math.E, p[0] / p[1], 1e-6);
	}

	@Test
	@DisplayName("Equal ratings give a uniform distribution")
	void equalRatingsAreUniform() {
		double[] p = RankingService.probabilities(new double[] { 4, 4, 4, 4 }, 1.0);
		for (double x : p) {
			assertEquals(0.25, x, EPS);
		}
	}

	@Test
	@DisplayName("Inverse transform sampling picks by cumulative probability")
	void sampleIndexUsesCumulative() {
		double[] p = { 0.5, 0.3, 0.2 };
		assertEquals(0, RankingService.sampleIndex(p, 0.0));
		assertEquals(0, RankingService.sampleIndex(p, 0.49));
		assertEquals(1, RankingService.sampleIndex(p, 0.5));
		assertEquals(1, RankingService.sampleIndex(p, 0.79));
		assertEquals(2, RankingService.sampleIndex(p, 0.8));
		assertEquals(2, RankingService.sampleIndex(p, 0.999999));
	}

	@Test
	@DisplayName("Over many draws each spot is picked about as often as its probability")
	void drawsMatchDistribution() {
		double[] p = RankingService.probabilities(new double[] { 4.6, 4.33, 3.6, 2.5 }, 1.0);
		int[] counts = new int[p.length];
		Random random = new Random(201); // fixed seed so the test always gives the same result
		int draws = 200_000;
		for (int i = 0; i < draws; i++) {
			counts[RankingService.sampleIndex(p, random.nextDouble())]++;
		}
		for (int i = 0; i < p.length; i++) {
			assertEquals(p[i], (double) counts[i] / draws, 0.01, "spot " + i);
		}
	}

	@Test
	@DisplayName("Picking from no spots returns null")
	void pickFromEmptyList() {
		assertNull(RankingService.pick(new ArrayList<>(), new Random(1)));
	}
}
