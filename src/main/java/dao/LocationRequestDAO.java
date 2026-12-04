package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import model.LocationRequest;
import util.DatabaseConnection;

public class LocationRequestDAO {

	private static final String BASE_SELECT =
			"SELECT q.*, u.Username AS requesterUsername FROM Requests q JOIN Users u ON q.UserID = u.UserID ";

	public int create(LocationRequest r) throws SQLException {
		String sql = "INSERT INTO Requests (UserID, locationName, Address, City, State, Zipcode, locationType, imageURL, Latitude, Longitude) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
			stmt.setInt(1, r.getUserID());
			stmt.setString(2, r.getLocationName());
			stmt.setString(3, r.getAddress());
			stmt.setString(4, r.getCity());
			stmt.setString(5, r.getState());
			stmt.setString(6, r.getZipcode());
			stmt.setString(7, LocationDAO.joinTypes(r.getLocationTypes()));
			stmt.setString(8, r.getImageURL());
			// where the user pinned it on the request form's map
			stmt.setObject(9, r.getLatitude(), Types.DECIMAL);
			stmt.setObject(10, r.getLongitude(), Types.DECIMAL);
			stmt.executeUpdate();
			try (ResultSet keys = stmt.getGeneratedKeys()) {
				return keys.next() ? keys.getInt(1) : -1;
			}
		}
	}

	// status is Pending, Approved or Rejected
	public List<LocationRequest> getByStatus(String status) throws SQLException {
		return query(BASE_SELECT + "WHERE q.reviewStatus = ? ORDER BY q.createdTime", status);
	}

	public List<LocationRequest> getByUser(int userID) throws SQLException {
		return query(BASE_SELECT + "WHERE q.UserID = ? ORDER BY q.createdTime DESC", userID);
	}

	// Turns a pending request into a real location. An admin supplies the map coordinates.
	// A request without a photo has an empty imageURL; the location gets NULL (no photo) instead.
	// Returns the new LocationID, or -1 if the request does not exist or was already handled.
	// Throws SQLException with error code 1062 if a location with that name and address already exists.
	public int approve(int requestID, int adminID, double latitude, double longitude) throws SQLException {
		String insert = "INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, imageURL) "
				+ "SELECT locationName, Address, City, State, Zipcode, ?, ?, locationType, NULLIF(imageURL, '') "
				+ "FROM Requests WHERE RequestID = ? AND reviewStatus = 'Pending'";
		String mark = "UPDATE Requests SET reviewStatus = 'Approved', ReviewedID = ?, Latitude = ?, Longitude = ? "
				+ "WHERE RequestID = ?";
		try (Connection conn = DatabaseConnection.getConnection()) {
			conn.setAutoCommit(false);
			try {
				int locationID = -1;
				try (PreparedStatement stmt = conn.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
					stmt.setDouble(1, latitude);
					stmt.setDouble(2, longitude);
					stmt.setInt(3, requestID);
					if (stmt.executeUpdate() > 0) {
						try (ResultSet keys = stmt.getGeneratedKeys()) {
							if (keys.next()) {
								locationID = keys.getInt(1);
							}
						}
					}
				}
				if (locationID == -1) {
					conn.rollback();
					return -1;
				}
				try (PreparedStatement stmt = conn.prepareStatement(mark)) {
					stmt.setInt(1, adminID);
					stmt.setDouble(2, latitude);
					stmt.setDouble(3, longitude);
					stmt.setInt(4, requestID);
					stmt.executeUpdate();
				}
				conn.commit();
				return locationID;
			} catch (SQLException e) {
				conn.rollback();
				throw e;
			}
		}
	}

	// Returns false if the request does not exist or was already handled
	public boolean reject(int requestID, int adminID) throws SQLException {
		String sql = "UPDATE Requests SET reviewStatus = 'Rejected', ReviewedID = ? "
				+ "WHERE RequestID = ? AND reviewStatus = 'Pending'";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, adminID);
			stmt.setInt(2, requestID);
			return stmt.executeUpdate() > 0;
		}
	}

	private List<LocationRequest> query(String sql, Object param) throws SQLException {
		List<LocationRequest> results = new ArrayList<>();
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setObject(1, param);
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					results.add(mapRow(rs));
				}
			}
		}
		return results;
	}

	private static LocationRequest mapRow(ResultSet rs) throws SQLException {
		LocationRequest r = new LocationRequest();
		r.setRequestID(rs.getInt("RequestID"));
		r.setUserID(rs.getInt("UserID"));
		r.setRequesterUsername(rs.getString("requesterUsername"));
		r.setLocationName(rs.getString("locationName"));
		r.setAddress(rs.getString("Address"));
		r.setCity(rs.getString("City"));
		r.setState(rs.getString("State"));
		r.setZipcode(rs.getString("Zipcode"));
		BigDecimal lat = rs.getBigDecimal("Latitude");
		r.setLatitude(lat == null ? null : lat.doubleValue());
		BigDecimal lng = rs.getBigDecimal("Longitude");
		r.setLongitude(lng == null ? null : lng.doubleValue());
		r.setLocationTypes(LocationDAO.splitTypes(rs.getString("locationType")));
		r.setImageURL(rs.getString("imageURL"));
		r.setReviewStatus(rs.getString("reviewStatus"));
		int reviewer = rs.getInt("ReviewedID");
		r.setReviewedID(rs.wasNull() ? null : Integer.valueOf(reviewer));
		r.setCreatedTime(rs.getTimestamp("createdTime"));
		return r;
	}
}
