package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import model.Location;
import util.DatabaseConnection;

public class LocationDAO {
	public static final List<String> ALLOWED_TYPES = List.of("Restaurant", "Study Spot", "Cafe");

	// Every filter is optional: pass null to skip it
	public List<Location> search(String type, Double minRating, String nameQuery) throws SQLException {
		StringBuilder sql = new StringBuilder("SELECT * FROM Locations WHERE 1=1");
		List<Object> params = new ArrayList<>();
		if (type != null && !type.isEmpty()) {
			sql.append(" AND FIND_IN_SET(?, locationType) > 0");
			params.add(type);
		}
		if (minRating != null) {
			sql.append(" AND averageRating >= ?");
			params.add(minRating);
		}
		if (nameQuery != null && !nameQuery.isEmpty()) {
			sql.append(" AND locationName LIKE ?");
			params.add("%" + nameQuery + "%");
		}
		sql.append(" ORDER BY averageRating DESC, locationName");

		List<Location> results = new ArrayList<>();
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
			for (int i = 0; i < params.size(); i++) {
				stmt.setObject(i + 1, params.get(i));
			}
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					results.add(mapRow(rs));
				}
			}
		}
		return results;
	}

	public Location getById(int id) throws SQLException {
		String sql = "SELECT * FROM Locations WHERE LocationID = ?";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, id);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next() ? mapRow(rs) : null;
			}
		}
	}

	// "Cafe,Study Spot" (how MySQL returns a SET) -> ["Cafe", "Study Spot"]
	public static List<String> splitTypes(String setValue) {
		if (setValue == null || setValue.isEmpty()) {
			return new ArrayList<>();
		}
		return new ArrayList<>(Arrays.asList(setValue.split(",")));
	}

	// ["Cafe", "Study Spot"] -> "Cafe,Study Spot" (how MySQL accepts a SET)
	public static String joinTypes(List<String> types) {
		return String.join(",", types);
	}

	public static Location mapRow(ResultSet rs) throws SQLException {
		Location loc = new Location();
		loc.setLocationID(rs.getInt("LocationID"));
		loc.setLocationName(rs.getString("locationName"));
		loc.setAddress(rs.getString("Address"));
		loc.setCity(rs.getString("City"));
		loc.setState(rs.getString("State"));
		loc.setZipcode(rs.getString("Zipcode"));
		loc.setLatitude(rs.getDouble("Latitude"));
		loc.setLongitude(rs.getDouble("Longitude"));
		loc.setLocationTypes(splitTypes(rs.getString("locationType")));
		loc.setImageURL(rs.getString("imageURL"));
		loc.setAverageRating(rs.getDouble("averageRating"));
		loc.setReviewCount(rs.getInt("reviewCount"));
		loc.setCreatedTime(rs.getTimestamp("createdTime"));
		loc.setDescription(rs.getString("description"));
		return loc;
	}
}
