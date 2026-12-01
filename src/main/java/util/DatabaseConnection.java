package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {
    static {
	    try {
			Class.forName("com.mysql.cj.jdbc.Driver");
        } 
		catch (ClassNotFoundException e) {
			throw new RuntimeException("MySQL driver not found", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection("jdbc:mysql://localhost/TrojanSpots?user=root&password=Adieno2628");
    }
    
}
