package dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;

import model.Location;
import model.Review;
import util.DatabaseConnection;

/*
 * Integration tests against the real TrojanSpots MySQL database (Testing Plan #5, #10, #18
 * and delete). Run database/TrojanSpots.sql and set your password in util/DatabaseConnection first.
 * The tests make their own users and location with unique names and remove them afterwards.
 * If MySQL can't be reached the tests are skipped, not failed.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ReviewDAOIntegrationTest {

	private final ReviewDAO reviewDAO = new ReviewDAO();
	private final LocationDAO locationDAO = new LocationDAO();
	private final String tag = "rvtest" + System.currentTimeMillis();

	private int authorID;
	private int otherUserID;
	private int locationID;
	private int reviewID;

	@BeforeAll
	void createTestData() {
		try (Connection conn = DatabaseConnection.getConnection()) {
			authorID = insertUser(conn, tag + "a");
			otherUserID = insertUser(conn, tag + "b");
			try (PreparedStatement stmt = conn.prepareStatement(
					"INSERT INTO Locations (locationName, Address, Zipcode, Latitude, Longitude, locationType) "
					+ "VALUES (?, '1 Test Way', '90007', 34.0205, -118.2856, 'Cafe')",
					Statement.RETURN_GENERATED_KEYS)) {
				stmt.setString(1, "Test Cafe " + tag);
				stmt.executeUpdate();
				locationID = generatedKey(stmt);
			}
		} catch (SQLException e) {
			Assumptions.abort("MySQL not reachable, skipping integration tests: " + e.getMessage());
		}
	}

	@AfterAll
	void removeTestData() throws SQLException {
		try (Connection conn = DatabaseConnection.getConnection()) {
			// Reviews and favorites are removed by ON DELETE CASCADE
			try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM Locations WHERE LocationID = ?")) {
				stmt.setInt(1, locationID);
				stmt.executeUpdate();
			}
			try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM Users WHERE UserID IN (?, ?)")) {
				stmt.setInt(1, authorID);
				stmt.setInt(2, otherUserID);
				stmt.executeUpdate();
			}
		} catch (SQLException e) {
			// nothing was created if the database was unreachable
		}
	}

	private static int insertUser(Connection conn, String username) throws SQLException {
		try (PreparedStatement stmt = conn.prepareStatement(
				"INSERT INTO Users (firstName, lastName, Username, USCEmail, Password, userType) "
				+ "VALUES ('Test', 'User', ?, ?, 'not-a-real-hash', 'Student')",
				Statement.RETURN_GENERATED_KEYS)) {
			stmt.setString(1, username);
			stmt.setString(2, username + "@usc.edu");
			stmt.executeUpdate();
			return generatedKey(stmt);
		}
	}

	private static int generatedKey(PreparedStatement stmt) throws SQLException {
		try (ResultSet keys = stmt.getGeneratedKeys()) {
			keys.next();
			return keys.getInt(1);
		}
	}

	@Test
	@Order(1)
	@DisplayName("#5 submitted review is saved with the right user and location and shows on both pages")
	void addReviewIsSavedAndListed() throws SQLException {
		reviewID = reviewDAO.add(authorID, locationID, 4, "Quiet, lots of outlets ☕");
		assertTrue(reviewID > 0);

		Review saved = reviewDAO.getById(reviewID);
		assertNotNull(saved);
		assertEquals(authorID, saved.getUserID());
		assertEquals(locationID, saved.getLocationID());
		assertEquals(4, saved.getStarRating());
		assertEquals("Quiet, lots of outlets ☕", saved.getReviewText());
		assertEquals(tag + "a", saved.getUsername());

		List<Review> forLocation = reviewDAO.getByLocation(locationID);
		assertEquals(1, forLocation.size());
		List<Review> forUser = reviewDAO.getByUser(authorID);
		assertEquals(1, forUser.size());
		assertEquals("Test Cafe " + tag, forUser.get(0).getLocationName());

		Location loc = locationDAO.getById(locationID);
		assertEquals(4.0, loc.getAverageRating(), 0.001);
		assertEquals(1, loc.getReviewCount());
	}

	@Test
	@Order(2)
	@DisplayName("#18 location average is recalculated in the database: 3, 4, 5 -> 4.0")
	void averageUpdatesInDatabase() throws SQLException {
		int second = reviewDAO.add(otherUserID, locationID, 3, null);
		int third = reviewDAO.add(otherUserID, locationID, 5, "Great");
		Location loc = locationDAO.getById(locationID);
		assertEquals(4.0, loc.getAverageRating(), 0.001);
		assertEquals(3, loc.getReviewCount());
		// put it back to just the author's review for the next tests
		assertTrue(reviewDAO.delete(second, otherUserID, false));
		assertTrue(reviewDAO.delete(third, otherUserID, false));
		assertEquals(1, locationDAO.getById(locationID).getReviewCount());
	}

	@Test
	@Order(3)
	@DisplayName("#10 editing a review saves the new rating and comment and updates the average")
	void editReview() throws SQLException {
		assertTrue(reviewDAO.update(reviewID, authorID, 2, "Got loud during midterms"));
		Review updated = reviewDAO.getById(reviewID);
		assertEquals(2, updated.getStarRating());
		assertEquals("Got loud during midterms", updated.getReviewText());
		assertEquals(2.0, locationDAO.getById(locationID).getAverageRating(), 0.001);
	}

	@Test
	@Order(4)
	@DisplayName("Another user cannot edit or delete someone else's review")
	void otherUserCannotChangeReview() throws SQLException {
		assertFalse(reviewDAO.update(reviewID, otherUserID, 5, "hijacked"));
		assertFalse(reviewDAO.delete(reviewID, otherUserID, false));
		assertEquals(2, reviewDAO.getById(reviewID).getStarRating());
	}

	@Test
	@Order(5)
	@DisplayName("Author can delete their review; the location goes back to 0 reviews")
	void deleteReview() throws SQLException {
		assertTrue(reviewDAO.delete(reviewID, authorID, false));
		assertNull(reviewDAO.getById(reviewID));
		Location loc = locationDAO.getById(locationID);
		assertEquals(0, loc.getReviewCount());
		assertEquals(0.0, loc.getAverageRating(), 0.001);
	}
}
