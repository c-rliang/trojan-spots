package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {
	private static final String DEFAULT_URL = "jdbc:mysql://localhost/TrojanSpots";

    static {
	    try {
			Class.forName("com.mysql.cj.jdbc.Driver");
        } 
		catch (ClassNotFoundException e) {
			throw new RuntimeException("MySQL driver not found", e);
        }
    }

    public static Connection getConnection() throws SQLException {
		String url = valueOrDefault(System.getenv("TROJANSPOTS_DB_URL"), DEFAULT_URL);
		String user = System.getenv("TROJANSPOTS_DB_USER");
		String password = System.getenv("TROJANSPOTS_DB_PASSWORD");
		if (user == null || user.isBlank() || password == null) {
			throw new SQLException(
					"Set TROJANSPOTS_DB_USER and TROJANSPOTS_DB_PASSWORD before starting Tomcat.");
		}
		return DriverManager.getConnection(url, user, password);
    }

	private static String valueOrDefault(String value, String defaultValue) {
		return value == null || value.isBlank() ? defaultValue : value;
	}
    
}
