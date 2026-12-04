package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import util.DatabaseConnection;

/*
 * Reports of reviews (table ReviewReports). Users report other people's reviews; admins see the open
 * reports and either delete the review (which deletes its reports) or dismiss them.
 */
public class ReportDAO {

	// The values allowed in ReviewReports.reason
	public static final List<String> REASONS = List.of("Spam", "Offensive", "Off-topic", "Inaccurate", "Other");

	// Throws SQLException with error code 1062 if this user already reported this review
	public int add(int reviewID, int userID, String reason, String details) throws SQLException {
		String sql = "INSERT INTO ReviewReports (ReviewID, UserID, reason, details) VALUES (?, ?, ?, ?)";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
			stmt.setInt(1, reviewID);
			stmt.setInt(2, userID);
			stmt.setString(3, reason);
			stmt.setString(4, details);
			stmt.executeUpdate();
			try (ResultSet keys = stmt.getGeneratedKeys()) {
				return keys.next() ? keys.getInt(1) : -1;
			}
		}
	}

	// Every open report, newest first, with who reported it: one map per report, ready to send as JSON
	public List<Map<String, Object>> getAll() throws SQLException {
		String sql = "SELECT rr.ReportID, rr.ReviewID, rr.reason, rr.details, rr.createdTime, u.Username "
				+ "FROM ReviewReports rr JOIN Users u ON u.UserID = rr.UserID "
				+ "ORDER BY rr.createdTime DESC, rr.ReportID DESC";
		List<Map<String, Object>> reports = new ArrayList<>();
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql);
				ResultSet rs = stmt.executeQuery()) {
			while (rs.next()) {
				Map<String, Object> m = new LinkedHashMap<>();
				m.put("reportID", rs.getInt("ReportID"));
				m.put("reviewID", rs.getInt("ReviewID"));
				m.put("reason", rs.getString("reason"));
				m.put("details", rs.getString("details"));
				Timestamp created = rs.getTimestamp("createdTime");
				m.put("createdTime", created == null ? null : created.getTime());
				m.put("reporter", rs.getString("Username"));
				reports.add(m);
			}
		}
		return reports;
	}

	// Dismisses (deletes) every report of one review; returns how many there were
	public int dismissForReview(int reviewID) throws SQLException {
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement("DELETE FROM ReviewReports WHERE ReviewID = ?")) {
			stmt.setInt(1, reviewID);
			return stmt.executeUpdate();
		}
	}
}
