package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import model.User;
import util.DatabaseConnection;
import util.PasswordUtil;

public class UserDAO {
	
    public boolean usernameExists(String username) throws SQLException {
		String sql = "SELECT 1 FROM Users WHERE Username = ?";
		try (Connection conn = DatabaseConnection.getConnection();
        PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, username);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next();
			}
		}
	}

	public boolean emailExists(String email) throws SQLException {
		String sql = "SELECT 1 FROM Users WHERE USCEmail = ?";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, email);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next();
			}
		}
	}

	// Creates a new user with a hashed password. Returns the new user's id.
	public int register(String fname, String lname, String username, String email, 
    String password, String userType, String verificationToken) throws SQLException {
		String sql = "INSERT INTO Users (firstName, lastName, Username, USCEmail, Password, userType, verificationToken) VALUES (?, ?, ?, ?, ?, ?, ?)";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
			stmt.setString(1, fname);
			stmt.setString(2, lname);
            stmt.setString(3, username);
            stmt.setString(4, email);
			stmt.setString(5, PasswordUtil.hash(password));
            stmt.setString(6, userType);
            stmt.setString(7, verificationToken);
			stmt.executeUpdate();
			try (ResultSet keys = stmt.getGeneratedKeys()) {
				return keys.next() ? keys.getInt(1) : -1;
			}
		}
	}

	// Returns the User if the username and password match, otherwise null
	public User login(String username, String password) throws SQLException {
		String sql = "SELECT * FROM Users WHERE Username = ?";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, username);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					User user = mapRow(rs);
					if (PasswordUtil.verify(password, user.getPassword())) {
						return user;
					}
				}
			}
		}
		return null;
	}

	public User getById(int id) throws SQLException {
		String sql = "SELECT * FROM Users WHERE UserID = ?";
		try (Connection conn = DatabaseConnection.getConnection();
		PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, id);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next() ? mapRow(rs) : null;
			}
		}
	}

    // Marks the account as verified if the token matches or returns false if the token is unknown
    public boolean verifyEmail(String token) throws SQLException {
		String sql = "UPDATE Users SET emailVerified = TRUE, verificationToken = NULL WHERE verificationToken = ?";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, token);
			return stmt.executeUpdate() > 0;
		}
	}

	// Converts one database row into a User object
	private User mapRow(ResultSet rs) throws SQLException {
		User user = new User();
		user.setId(rs.getInt("UserID"));
        user.setFirstName(rs.getString("firstName"));
        user.setLastName(rs.getString("lastName"));
		user.setUsername(rs.getString("Username"));
		user.setEmail(rs.getString("USCEmail"));
		user.setPassword(rs.getString("Password"));
        user.setAdminStatus(rs.getBoolean("adminStatus"));
        user.setCreatedTime(rs.getDate("createdTime").toLocalDate());
        user.setUserType(rs.getString("userType"));
		user.setProfilePicURL(rs.getString("profilePictureURL"));
        user.setEmailVerification(rs.getBoolean("emailVerified"));
        user.setVerificationToken(rs.getString("verificationToken"));
		return user;
	}
}
