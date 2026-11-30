package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import model.Review;
import util.DatabaseConnection;

public class ReviewDAO {

	private static final String BASE_SELECT =
			"SELECT r.*, u.Username, u.profilePictureURL, l.locationName "
			+ "FROM Reviews r "
			+ "JOIN Users u ON r.UserID = u.UserID "
			+ "JOIN Locations l ON r.LocationID = l.LocationID ";

	// Saves the review, its tags and its photos together, then updates the location's average rating.
	public int add(int userID, int locationID, int starRating, String reviewText) throws SQLException {
        String sql = "INSERT INTO Reviews (UserID, LocationID, starRating, reviewText) VALUES (?, ?, ?, ?)";
		try (Connection conn = DatabaseConnection.getConnection();
        PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, userID);
            stmt.setInt(2, locationID);
            stmt.setInt(3, starRating);
            stmt.setString(4, reviewText);
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
			}
		}
	}

	// Owners can delete their own reviews; admins can delete any. Returns false if nothing was deleted.
	public boolean delete(int reviewID, int requesterID, boolean isAdmin) throws SQLException {
		try (Connection conn = DatabaseConnection.getConnection()) {
			conn.setAutoCommit(false);
			try {
				int locationID = -1;
				String find = isAdmin
						? "SELECT LocationID FROM Reviews WHERE ReviewID = ?"
						: "SELECT LocationID FROM Reviews WHERE ReviewID = ? AND UserID = ?";
				try (PreparedStatement stmt = conn.prepareStatement(find)) {
					stmt.setInt(1, reviewID);
					if (!isAdmin) {
						stmt.setInt(2, requesterID);
					}
					try (ResultSet rs = stmt.executeQuery()) {
						if (rs.next()) {
							locationID = rs.getInt(1);
						}
					}
				}
				if (locationID == -1) {
					conn.rollback();
					return false;
				}
				try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM Reviews WHERE ReviewID = ?")) {
					stmt.setInt(1, reviewID);
					stmt.executeUpdate();
				}
				refreshRating(conn, locationID);
				conn.commit();
				return true;
			} catch (SQLException e) {
				conn.rollback();
				throw e;
			}
		}
	}

	public Review getById(int reviewID) throws SQLException {
		List<Review> found = query(BASE_SELECT + "WHERE r.ReviewID = ?", reviewID);
		return found.isEmpty() ? null : found.get(0);
	}

	public List<Review> getByLocation(int locationID) throws SQLException {
		return query(BASE_SELECT + "WHERE r.LocationID = ? ORDER BY r.postedTime DESC", locationID);
	}

	public List<Review> getByUser(int userID) throws SQLException {
		return query(BASE_SELECT + "WHERE r.UserID = ? ORDER BY r.postedTime DESC", userID);
	}

	private List<Review> query(String sql, int id) throws SQLException {
		List<Review> reviews = new ArrayList<>();
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, id);
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					reviews.add(mapRow(rs));
				}
			}
		}
		return reviews;
	}

	// Recalculates the location's average rating and review count from its reviews
	private void refreshRating(Connection conn, int locationID) throws SQLException {
		String sql = "UPDATE Locations SET "
				+ "averageRating = COALESCE((SELECT ROUND(AVG(starRating), 2) FROM Reviews WHERE LocationID = ?), 0), "
				+ "reviewCount = (SELECT COUNT(*) FROM Reviews WHERE LocationID = ?) "
				+ "WHERE LocationID = ?";
		try (PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, locationID);
			stmt.setInt(2, locationID);
			stmt.setInt(3, locationID);
			stmt.executeUpdate();
		}
	}

	private static Review mapRow(ResultSet rs) throws SQLException {
		Review r = new Review();
		r.setReviewID(rs.getInt("ReviewID"));
		r.setUserID(rs.getInt("UserID"));
		r.setLocationID(rs.getInt("LocationID"));
		r.setStarRating(rs.getInt("starRating"));
		r.setReviewText(rs.getString("reviewText"));
		r.setPostedTime(rs.getTimestamp("postedTime"));
		r.setUpdatedTime(rs.getTimestamp("updatedTime"));
		r.setUsername(rs.getString("Username"));
		r.setLocationName(rs.getString("locationName"));
		return r;
	}
}