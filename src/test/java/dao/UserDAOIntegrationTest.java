package dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import model.User;
import util.DatabaseConnection;
import util.PasswordUtil;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UserDAOIntegrationTest {

	private final UserDAO userDAO = new UserDAO();
	private final String username = "authtest" + System.currentTimeMillis();
	private final String email = username + "@usc.edu";
	private final String password = " Trojan12 ";
	private int userID;

	@BeforeAll
	void registerTestAccount() throws SQLException {
		try (Connection conn = DatabaseConnection.getConnection()) {
		} catch (SQLException e) {
			Assumptions.assumeTrue(false, "MySQL is not available.");
		}
		userID = userDAO.register("Tommy", "Trojan", username, email, password, "Other", null);
		assertTrue(userID > 0);
	}

	@AfterAll
	void removeTestAccount() throws SQLException {
		if (userID > 0) {
			try (Connection conn = DatabaseConnection.getConnection();
					PreparedStatement stmt = conn.prepareStatement("DELETE FROM Users WHERE UserID = ?")) {
				stmt.setInt(1, userID);
				stmt.executeUpdate();
			}
		}
	}

	@Test
	void storesNamesSeparatelyAndHashesPasswordWithoutGrantingPrivileges() throws SQLException {
		User user = userDAO.getById(userID);
		assertEquals("Tommy", user.getFirstName());
		assertEquals("Trojan", user.getLastName());
		assertEquals(username, user.getUsername());
		assertNotEquals(password, user.getPassword());
		assertTrue(PasswordUtil.verify(password, user.getPassword()));
		assertFalse(user.getAdminStatus());
		assertEquals("Other", user.getUserType());
		assertFalse(user.getEmailVerification());
		assertNull(user.getVerificationToken());
	}

	@Test
	void logsInByUsernameOrEmailWithoutEmailVerification() throws SQLException {
		assertEquals(userID, userDAO.login(username, password).getId());
		assertEquals(userID, userDAO.login(email, password).getId());
		assertNotNull(userDAO.login(email.toUpperCase(), password));
	}

	@Test
	void rejectsIncorrectCredentialsAndDoesNotTrimPasswords() throws SQLException {
		assertNull(userDAO.login(username, "WrongPassword1"));
		assertNull(userDAO.login(email, password.trim()));
		assertNull(userDAO.login(username + "missing", password));
	}

	@Test
	void rejectsDuplicateUsernamesAndEmails() throws SQLException {
		assertTrue(userDAO.usernameExists(username));
		assertTrue(userDAO.emailExists(email));
		assertThrows(SQLException.class,
				() -> userDAO.register("Other", "User", username, username + "new@usc.edu", password, "Other", null));
		assertThrows(SQLException.class,
				() -> userDAO.register("Other", "User", username + "new", email, password, "Other", null));
	}
}
