package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import model.Location;
import util.DatabaseConnection;

public class FavoriteDAO {

	public boolean isFavorite(int userID, int locationID) throws SQLException {
		String sql = "SELECT 1 FROM Favorites WHERE UserID = ? AND LocationID = ?";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, userID);
			stmt.setInt(2, locationID);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next();
			}
		}
	}

	public void add(int userID, int locationID) throws SQLException {
		String sql = "INSERT IGNORE INTO Favorites (UserID, LocationID) VALUES (?, ?)";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, userID);
			stmt.setInt(2, locationID);
			stmt.executeUpdate();
		}
	}

	public void remove(int userID, int locationID) throws SQLException {
		String sql = "DELETE FROM Favorites WHERE UserID = ? AND LocationID = ?";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, userID);
			stmt.setInt(2, locationID);
			stmt.executeUpdate();
		}
	}

	// Adds the favorite if it is not there, removes it if it is. Returns true if it is now a favorite.
	public boolean toggle(int userID, int locationID) throws SQLException {
		if (isFavorite(userID, locationID)) {
			remove(userID, locationID);
			return false;
		}
		add(userID, locationID);
		return true;
	}

	// The user's favorite locations with their opening hours, most recently added first
	public List<Location> getFavorites(int userID) throws SQLException {
		String sql = "SELECT l.* FROM Favorites f JOIN Locations l ON f.LocationID = l.LocationID "
				+ "WHERE f.UserID = ? ORDER BY f.createdTime DESC, l.locationName";
		List<Location> favorites = new ArrayList<>();
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, userID);
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					favorites.add(LocationDAO.mapRow(rs));
				}
			}
			LocationDAO.attachHours(conn, favorites);
		}
		return favorites;
	}
}
