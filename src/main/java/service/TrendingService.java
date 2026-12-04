package service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import util.DatabaseConnection;

/*
 * "Trending this week": the TOP_K spots with the most reviews in the last WINDOW_DAYS days.
 *
 * util.BackgroundTasks calls refresh() on a background thread every few minutes. It counts each spot's
 * recent reviews with one query, then keeps the best TOP_K with a PriorityQueue used as a min-heap of
 * size k: every spot is offered to the heap, and whenever it holds more than k the weakest is removed.
 * That's O(n log k) instead of sorting all n spots.
 *
 * Ranking: more recent reviews first; ties go to the spot reviewed most recently, then the lower ID.
 *
 * The result is published as an unmodifiable map in a volatile field. Tomcat's request threads only
 * read it, and the background thread replaces the whole map at once, so readers always see either the
 * old result or the new one, never a half-built one, and no locking is needed.
 */
public final class TrendingService {

	/** How many spots get the Trending badge */
	public static final int TOP_K = 3;
	/** Reviews from this many days back count as recent */
	public static final int WINDOW_DAYS = 7;
	/** A spot needs at least this many recent reviews to trend */
	public static final int MIN_RECENT_REVIEWS = 1;

	/** One spot's recent review activity */
	public static final class Activity {
		private final int locationID;
		private final int recentReviews;
		private final long latestReviewMillis;

		public Activity(int locationID, int recentReviews, long latestReviewMillis) {
			this.locationID = locationID;
			this.recentReviews = recentReviews;
			this.latestReviewMillis = latestReviewMillis;
		}

		public int getLocationID() { return locationID; }
		public int getRecentReviews() { return recentReviews; }
		public long getLatestReviewMillis() { return latestReviewMillis; }
	}

	/** Best first: more recent reviews, then newest review, then lower ID */
	static final Comparator<Activity> BEST_FIRST = Comparator
			.comparingInt(Activity::getRecentReviews).reversed()
			.thenComparing(Comparator.comparingLong(Activity::getLatestReviewMillis).reversed())
			.thenComparingInt(Activity::getLocationID);

	/** locationID -> recent reviews, for the trending spots only, best first */
	private static volatile Map<Integer, Integer> trending = Collections.emptyMap();

	private TrendingService() {}

	/** Recent reviews for a trending spot, or null if the spot isn't trending */
	public static Integer recentReviews(int locationID) {
		return trending.get(locationID);
	}

	/** The trending spots (locationID -> recent reviews), best first */
	public static Map<Integer, Integer> getTrending() {
		return trending;
	}

	/**
	 * The k best spots with at least minReviews recent reviews, best first.
	 * Uses a min-heap of size k: the root is always the weakest spot kept so far.
	 */
	public static List<Activity> topK(List<Activity> activity, int k, int minReviews) {
		List<Activity> result = new ArrayList<>();
		if (k <= 0) {
			return result;
		}
		// Reversed order puts the weakest spot at the head of the queue
		PriorityQueue<Activity> heap = new PriorityQueue<>(k + 1, BEST_FIRST.reversed());
		for (Activity a : activity) {
			if (a.getRecentReviews() < minReviews) {
				continue;
			}
			heap.offer(a);
			if (heap.size() > k) {
				heap.poll(); // drop the weakest
			}
		}
		// Polling gives weakest first, so add to the front to end up best first
		while (!heap.isEmpty()) {
			result.add(0, heap.poll());
		}
		return result;
	}

	/** Recounts recent reviews and replaces the trending spots. Called by util.BackgroundTasks. */
	public static Map<Integer, Integer> refresh() throws SQLException {
		String sql = "SELECT LocationID, COUNT(*) AS recent, MAX(postedTime) AS latest FROM Reviews "
				+ "WHERE postedTime >= DATE_SUB(NOW(), INTERVAL ? DAY) GROUP BY LocationID";
		List<Activity> activity = new ArrayList<>();
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, WINDOW_DAYS);
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					Timestamp latest = rs.getTimestamp("latest");
					activity.add(new Activity(rs.getInt("LocationID"), rs.getInt("recent"),
							latest == null ? 0 : latest.getTime()));
				}
			}
		}
		Map<Integer, Integer> next = new LinkedHashMap<>();
		for (Activity a : topK(activity, TOP_K, MIN_RECENT_REVIEWS)) {
			next.put(a.getLocationID(), a.getRecentReviews());
		}
		trending = Collections.unmodifiableMap(next);
		return trending;
	}
}
