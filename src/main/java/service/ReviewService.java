package service;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import model.Review;

/*
 * Rules for reviews that do not need the database: checking a submission,
 * counting characters, sorting a location's reviews and averaging ratings.
 * Kept separate from the servlet and DAO so they can be unit tested.
 */
public class ReviewService {

	public static final int MIN_RATING = 1;
	public static final int MAX_RATING = 5;
	public static final int MAX_REVIEW_CHARACTERS = 500;

	public static final String SORT_NEWEST = "newest";
	public static final String SORT_HIGHEST = "highest";
	public static final String SORT_LOWEST = "lowest";

	private ReviewService() {}

	/*
	 * Counts characters the way a reader sees them: an emoji, an accented letter or a
	 * character from any language counts as one, even when Java stores it as several chars
	 * (e.g. "👍🏽" is 4 chars in a String but 1 character here). Java 20+ BreakIterator
	 * splits text into these "grapheme clusters".
	 */
	public static int countCharacters(String text) {
		if (text == null || text.isEmpty()) {
			return 0;
		}
		BreakIterator it = BreakIterator.getCharacterInstance();
		it.setText(text);
		int count = 0;
		while (it.next() != BreakIterator.DONE) {
			count++;
		}
		return count;
	}

	// Trims the comment and turns a blank one into null (a written comment is optional)
	public static String cleanText(String text) {
		if (text == null) {
			return null;
		}
		String trimmed = text.strip();
		return trimmed.isEmpty() ? null : trimmed;
	}

	/*
	 * Returns an error message to show the user, or null if the review can be saved.
	 * starRating is an Integer so a missing rating (null) can be told apart from a bad one.
	 */
	public static String validate(Integer starRating, String reviewText) {
		if (starRating == null) {
			return "Please select a star rating.";
		}
		if (starRating < MIN_RATING || starRating > MAX_RATING) {
			return "Star rating must be between " + MIN_RATING + " and " + MAX_RATING + ".";
		}
		int length = countCharacters(cleanText(reviewText));
		if (length > MAX_REVIEW_CHARACTERS) {
			return "Your review is " + length + " characters long. The limit is "
					+ MAX_REVIEW_CHARACTERS + " characters.";
		}
		return null;
	}

	// Average star rating rounded to 2 decimals; 0.0 when there are no reviews
	public static double averageRating(List<Review> reviews) {
		if (reviews == null || reviews.isEmpty()) {
			return 0.0;
		}
		int total = 0;
		for (Review r : reviews) {
			total += r.getStarRating();
		}
		return Math.round(total * 100.0 / reviews.size()) / 100.0;
	}

	public static boolean isValidSort(String sort) {
		return SORT_NEWEST.equals(sort) || SORT_HIGHEST.equals(sort) || SORT_LOWEST.equals(sort);
	}

	/*
	 * Returns a new list in the requested order: "newest" (default), "highest" (best to worst)
	 * or "lowest" (worst to best). Reviews with the same rating are shown newest first.
	 */
	public static List<Review> sort(List<Review> reviews, String sort) {
		List<Review> sorted = new ArrayList<>(reviews);
		Comparator<Review> newestFirst = Comparator.comparingLong(ReviewService::postedMillis).reversed();
		Comparator<Review> order;
		if (SORT_HIGHEST.equals(sort)) {
			order = Comparator.comparingInt(Review::getStarRating).reversed().thenComparing(newestFirst);
		} else if (SORT_LOWEST.equals(sort)) {
			order = Comparator.comparingInt(Review::getStarRating).thenComparing(newestFirst);
		} else {
			order = newestFirst.thenComparing(Comparator.comparingInt(Review::getReviewID).reversed());
		}
		sorted.sort(order);
		return sorted;
	}

	private static long postedMillis(Review r) {
		return r.getPostedTime() == null ? 0L : r.getPostedTime().getTime();
	}
}
