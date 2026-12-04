package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/*
 * Opens connections to the TrojanSpots MySQL database.
 *
 * Your own MySQL login goes in src/main/java/db.properties (db.url, db.user, db.password; copy
 * db.properties.example). That file is ignored by git, so each teammate keeps their own password out of
 * the repo. It is read by util.AppConfig. Without it, the placeholder URL below is used.
 */
public class DatabaseConnection {
	private static final String FALLBACK_URL = "jdbc:mysql://localhost/TrojanSpots?user=root&password=...";

	static {
		try {
			Class.forName("com.mysql.cj.jdbc.Driver");
		} catch (ClassNotFoundException e) {
			throw new RuntimeException("MySQL driver not found", e);
		}
	}

	public static Connection getConnection() throws SQLException {
		String url = AppConfig.get("db.url");
		String user = AppConfig.get("db.user");
		if (url == null) {
			url = FALLBACK_URL;
		}
		if (user != null) {
			String password = AppConfig.raw("db.password");
			return DriverManager.getConnection(url, user, password == null ? "" : password);
		}
		return DriverManager.getConnection(url);
	}
}
