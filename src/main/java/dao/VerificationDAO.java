package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import util.DatabaseConnection;
import util.PasswordUtil;

/*
 * Email verification codes, kept on the user's row in Users:
 *   verificationToken     the 6-digit code, hashed like a password (never stored as plain digits)
 *   verificationExpires   when the code stops working (CODE_MINUTES after it was sent)
 *   verificationAttempts  wrong guesses so far; after MAX_ATTEMPTS the code stops working
 * Times are worked out by MySQL (NOW()), so the Java and database clocks don't need to agree.
 */
public class VerificationDAO {

	public static final int CODE_MINUTES = 15;
	public static final int MAX_ATTEMPTS = 5;
	public static final int RESEND_SECONDS = 60; // how long to wait before sending another code

	public enum Result { VERIFIED, ALREADY_VERIFIED, WRONG_CODE, TOO_MANY_ATTEMPTS, EXPIRED, NO_ACCOUNT }

	// Stores a new code for this account (replacing any old one) and resets the wrong-guess count
	public void saveCode(int userID, String code) throws SQLException {
		String sql = "UPDATE Users SET verificationToken = ?, "
				+ "verificationExpires = NOW() + INTERVAL " + CODE_MINUTES + " MINUTE, verificationAttempts = 0 "
				+ "WHERE UserID = ? AND emailVerified = FALSE";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, PasswordUtil.hash(code));
			stmt.setInt(2, userID);
			stmt.executeUpdate();
		}
	}

	// True if a code was sent to this account less than RESEND_SECONDS ago
	public boolean sentRecently(int userID) throws SQLException {
		String sql = "SELECT 1 FROM Users WHERE UserID = ? AND verificationExpires IS NOT NULL "
				+ "AND verificationExpires > NOW() + INTERVAL " + (CODE_MINUTES * 60 - RESEND_SECONDS) + " SECOND";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, userID);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next();
			}
		}
	}

	// True if the account has a code that still works (not expired, not used up)
	public boolean hasActiveCode(int userID) throws SQLException {
		String sql = "SELECT 1 FROM Users WHERE UserID = ? AND verificationToken IS NOT NULL "
				+ "AND verificationExpires > NOW() AND verificationAttempts < ?";
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, userID);
			stmt.setInt(2, MAX_ATTEMPTS);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next();
			}
		}
	}

	// Checks a typed code. On success the email is marked verified and the code is cleared.
	public Result check(int userID, String code) throws SQLException {
		String select = "SELECT emailVerified, verificationToken, verificationAttempts, "
				+ "(verificationExpires IS NOT NULL AND verificationExpires > NOW()) AS stillValid "
				+ "FROM Users WHERE UserID = ?";
		try (Connection conn = DatabaseConnection.getConnection()) {
			boolean verified;
			String stored;
			int attempts;
			boolean stillValid;
			try (PreparedStatement stmt = conn.prepareStatement(select)) {
				stmt.setInt(1, userID);
				try (ResultSet rs = stmt.executeQuery()) {
					if (!rs.next()) {
						return Result.NO_ACCOUNT;
					}
					verified = rs.getBoolean("emailVerified");
					stored = rs.getString("verificationToken");
					attempts = rs.getInt("verificationAttempts");
					stillValid = rs.getBoolean("stillValid");
				}
			}
			if (verified) {
				return Result.ALREADY_VERIFIED;
			}
			if (stored == null || !stillValid) {
				return Result.EXPIRED;
			}
			if (attempts >= MAX_ATTEMPTS) {
				return Result.TOO_MANY_ATTEMPTS;
			}
			if (!PasswordUtil.verify(code, stored)) {
				try (PreparedStatement stmt = conn.prepareStatement(
						"UPDATE Users SET verificationAttempts = verificationAttempts + 1 WHERE UserID = ?")) {
					stmt.setInt(1, userID);
					stmt.executeUpdate();
				}
				return attempts + 1 >= MAX_ATTEMPTS ? Result.TOO_MANY_ATTEMPTS : Result.WRONG_CODE;
			}
			try (PreparedStatement stmt = conn.prepareStatement("UPDATE Users SET emailVerified = TRUE, "
					+ "verificationToken = NULL, verificationExpires = NULL, verificationAttempts = 0 WHERE UserID = ?")) {
				stmt.setInt(1, userID);
				stmt.executeUpdate();
			}
			return Result.VERIFIED;
		}
	}

	// How many wrong guesses are left on the current code
	public int attemptsLeft(int userID) throws SQLException {
		try (Connection conn = DatabaseConnection.getConnection();
				PreparedStatement stmt = conn.prepareStatement("SELECT verificationAttempts FROM Users WHERE UserID = ?")) {
			stmt.setInt(1, userID);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next() ? Math.max(0, MAX_ATTEMPTS - rs.getInt(1)) : 0;
			}
		}
	}
}
