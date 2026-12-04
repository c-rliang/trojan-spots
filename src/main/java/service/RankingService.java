package service;

import java.util.List;
import java.util.Random;

import model.Location;

/*
 * Weighted random sampling for "Surprise Me" on the Explore page.
 *
 * Spots are picked at random, but not uniformly: the chance of each spot follows a softmax
 * distribution over the ratings,
 *
 *     P(spot i) = e^(r_i / T) / sum over j of e^(r_j / T)
 *
 * so better-rated spots come up more often while every spot keeps some chance. T (temperature)
 * sets how strongly the ratings matter: at T = 1 a spot one star better is e ≈ 2.7 times as likely.
 * A spot with no reviews yet counts as UNRATED_RATING (middle of the scale), so new spots still
 * get picked.
 *
 * The pick itself uses inverse transform sampling: draw u uniformly from [0, 1) and take the
 * first spot whose cumulative probability passes u.
 */
public final class RankingService {

	/** Softmax temperature */
	public static final double TEMPERATURE = 1.0;
	/** Rating used for a spot with no reviews yet */
	public static final double UNRATED_RATING = 3.0;

	private RankingService() {}

	/** The rating Surprise Me weights a spot by: its average, or UNRATED_RATING with no reviews */
	public static double rating(Location loc) {
		return loc.getReviewCount() > 0 ? loc.getAverageRating() : UNRATED_RATING;
	}

	/** Softmax: P(i) = e^(r_i / T) / sum_j e^(r_j / T). The probabilities add up to 1. */
	public static double[] probabilities(double[] ratings, double temperature) {
		double[] p = new double[ratings.length];
		if (ratings.length == 0) {
			return p;
		}
		// Subtracting the max doesn't change the result but keeps e^x from overflowing
		double max = Double.NEGATIVE_INFINITY;
		for (double r : ratings) {
			max = Math.max(max, r);
		}
		double total = 0;
		for (int i = 0; i < ratings.length; i++) {
			p[i] = Math.exp((ratings[i] - max) / temperature);
			total += p[i];
		}
		for (int i = 0; i < p.length; i++) {
			p[i] /= total;
		}
		return p;
	}

	/** Inverse transform sampling: the first index whose cumulative probability is above u (0 <= u < 1) */
	public static int sampleIndex(double[] probabilities, double u) {
		double cumulative = 0;
		for (int i = 0; i < probabilities.length; i++) {
			cumulative += probabilities[i];
			if (u < cumulative) {
				return i;
			}
		}
		return probabilities.length - 1; // u landed past the end through rounding
	}

	/** A spot picked at random and the probability it had of being picked */
	public static final class Pick {
		private final Location location;
		private final double probability;

		Pick(Location location, double probability) {
			this.location = location;
			this.probability = probability;
		}

		public Location getLocation() { return location; }
		public double getProbability() { return probability; }
	}

	/** Picks one of these spots, weighted by rating. Returns null for an empty list. */
	public static Pick pick(List<Location> spots, Random random) {
		if (spots.isEmpty()) {
			return null;
		}
		double[] ratings = new double[spots.size()];
		for (int i = 0; i < ratings.length; i++) {
			ratings[i] = rating(spots.get(i));
		}
		double[] p = probabilities(ratings, TEMPERATURE);
		int i = sampleIndex(p, random.nextDouble());
		return new Pick(spots.get(i), p[i]);
	}
}
