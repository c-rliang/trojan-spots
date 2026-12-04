package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import model.Location;
import model.LocationTag;
import model.OpeningHours;
import util.DatabaseConnection;

public class LocationDAO {
	// Both lists come from model.LocationTag, the one place the standard tags are defined
	public static final List<String> ALLOWED_TYPES = LocationTag.valuesIn(LocationTag.Category.TYPE);
	public static final List<String> ALLOWED_FEATURES = LocationTag.valuesIn(LocationTag.Category.FEATURE);

	// Every location, best rated first
	public List<Location> getAll() throws SQLException {
		return search(null, null, null, null);
	}

	/*
	 * Every filter is optional: pass null (or an empty list) to skip it.
	 *   types      a location matches if it has ANY of these types
	 *   features   a location must have ALL of these features
	 *   minRating  average rating is at least this
	 *   nameQuery  name contains this text
	 * Results are best rated first and include each location's opening hours.
	 */
	public List<Location> search(List<String> types, List<String> features, Double minRating, String nameQuery)
			throws SQLException {
		StringBuilder sql = new StringBuilder("SELECT * FROM Locations WHERE 1=1");
		List<Object> params = new ArrayList<>();
		if (types != null && !types.isEmpty()) {
			sql.append(" AND (")
					.append(String.join(" OR ", Collections.nCopies(types.size(), "FIND_IN_SET(?, locationType) > 0")))
					.append(")");
			params.addAll(types);
		}
		if (features != null) {
			for (String feature : features) {
				sql.append(" AND FIND_IN_SET(?, features) > 0");
				params.add(feature);
			}
		}
		if (minRating != null) {
			sql.append(" AND averageRating >= ?");
			params.add(minRating);
		}
		if (nameQuery != null && !nameQuery.isEmpty()) {
			sql.append(" AND locationName LIKE ?");
			params.add("%" + escapeLike(nameQuery) + "%");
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
			attachHours(conn, results);
		}
		return results;
	}

	// One location with its opening hours, or null if there is no such location
	public Location getById(int id) throws SQLException {
		String sql = "SELECT * FROM Locations WHERE LocationID = ?";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, id);
			Location loc;
			try (ResultSet rs = stmt.executeQuery()) {
				if (!rs.next()) {
					return null;
				}
				loc = mapRow(rs);
			}
			attachHours(conn, List.of(loc));
			return loc;
		}
	}

	/*
	 * Saves an admin's changes: name, address, zip code, map position, types, features and description.
	 * Returns false if there is no such location.
	 * Throws SQLException with error code 1062 if another location already has this name and address.
	 */
	public boolean update(Location loc) throws SQLException {
		String sql = "UPDATE Locations SET locationName = ?, Address = ?, Zipcode = ?, Latitude = ?, Longitude = ?, "
				+ "locationType = ?, features = ?, description = ? WHERE LocationID = ?";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, loc.getLocationName());
			stmt.setString(2, loc.getAddress());
			stmt.setString(3, loc.getZipcode());
			stmt.setDouble(4, loc.getLatitude());
			stmt.setDouble(5, loc.getLongitude());
			stmt.setString(6, joinTypes(loc.getLocationTypes()));
			stmt.setString(7, String.join(",", loc.getFeatures()));
			stmt.setString(8, loc.getDescription());
			stmt.setInt(9, loc.getLocationID());
			return stmt.executeUpdate() > 0;
		}
	}

	// Removes a location. Its reviews, opening hours and favorites go with it (ON DELETE CASCADE).
	// Returns false if there is no such location.
	public boolean delete(int locationID) throws SQLException {
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement("DELETE FROM Locations WHERE LocationID = ?")) {
			stmt.setInt(1, locationID);
			return stmt.executeUpdate() > 0;
		}
	}

	// Loads the LocationHours rows for all the given locations with a single query
	public static void attachHours(Connection conn, List<Location> locations) throws SQLException {
		if (locations.isEmpty()) {
			return;
		}
		Map<Integer, Location> byId = new LinkedHashMap<>();
		for (Location loc : locations) {
			byId.put(loc.getLocationID(), loc);
		}
		// TIME_FORMAT gives "HH:mm" text and keeps hours past 24 (e.g. "26:00") as they are
		String sql = "SELECT LocationID, dayOfWeek, "
				+ "TIME_FORMAT(openTime, '%H:%i') AS openText, TIME_FORMAT(closeTime, '%H:%i') AS closeText "
				+ "FROM LocationHours WHERE LocationID IN ("
				+ String.join(", ", Collections.nCopies(byId.size(), "?"))
				+ ") ORDER BY LocationID, dayOfWeek";
		try (PreparedStatement stmt = conn.prepareStatement(sql)) {
			int i = 1;
			for (int id : byId.keySet()) {
				stmt.setInt(i++, id);
			}
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					byId.get(rs.getInt("LocationID")).getHours().add(new OpeningHours(
							rs.getInt("dayOfWeek"), rs.getString("openText"), rs.getString("closeText")));
				}
			}
		}
	}

	// Makes % and _ in user input match literally inside LIKE
	private static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	// "Cafe,Study Spot" (how MySQL returns a SET column) -> ["Cafe", "Study Spot"]
	public static List<String> splitSet(String setValue) {
		if (setValue == null || setValue.isEmpty()) {
			return new ArrayList<>();
		}
		return new ArrayList<>(Arrays.asList(setValue.split(",")));
	}

	public static List<String> splitTypes(String setValue) {
		return splitSet(setValue);
	}

	// ["Cafe", "Study Spot"] -> "Cafe,Study Spot" (how MySQL accepts a SET)
	public static String joinTypes(List<String> types) {
		return String.join(",", types);
	}

	// Converts one Locations row. Opening hours live in another table: search() and getById() add them.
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
		loc.setLocationTypes(splitSet(rs.getString("locationType")));
		loc.setFeatures(splitSet(rs.getString("features")));
		loc.setImageURL(rs.getString("imageURL"));
		loc.setImageCredit(rs.getString("imageCredit"));
		loc.setImageSourceURL(rs.getString("imageSourceURL"));
		loc.setAverageRating(rs.getDouble("averageRating"));
		loc.setReviewCount(rs.getInt("reviewCount"));
		loc.setCreatedTime(rs.getTimestamp("createdTime"));
		loc.setDescription(rs.getString("description"));
		return loc;
	}
}
