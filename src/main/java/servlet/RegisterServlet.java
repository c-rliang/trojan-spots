package servlet;

import java.io.IOException;
import java.io.Reader;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dao.UserDAO;
import dao.VerificationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.User;
import service.RegistrationService;
import util.EmailVerification;

@WebServlet("/api/register")
public class RegisterServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	// The values allowed in Users.userType
	private static final List<String> USER_TYPES = List.of("Student", "Professor", "Staff", "Alumni", "Other");

	private final UserDAO userDAO = new UserDAO();
	private final VerificationDAO verificationDAO = new VerificationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		String contentType = request.getContentType();
		if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
			sendError(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Send the registration details as JSON.");
			return;
		}
		JsonObject json = readJson(request);
		if (json == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "The request body must be a JSON object.");
			return;
		}
		String firstName = trimmedString(json.get("firstName"));
		String lastName = trimmedString(json.get("lastName"));
		String username = trimmedString(json.get("username"));
		String email = trimmedString(json.get("email"));
		if (email != null) {
			email = email.toLowerCase(Locale.ROOT);
		}
		String password = stringOrNull(json.get("password"));
		String confirmPassword = stringOrNull(json.get("confirmPassword"));
		// Who they are at USC (Users.userType); older pages that don't send it get "Other"
		String userType = trimmedString(json.get("userType"));
		if (userType == null || userType.isEmpty()) {
			userType = "Other";
		}
		String problem = RegistrationService.validate(firstName, lastName, username, email, password, confirmPassword);
		if (problem == null && !USER_TYPES.contains(userType)) {
			problem = "Please choose who you are at USC.";
		}
		if (problem != null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
			return;
		}
		try {
			// An account only really exists once its email is verified. Sign-ups that were never verified
			// are pending: after a day they're removed, and before that signing up again replaces them.
			userDAO.deleteStaleUnverified();
			User pending = userDAO.getByEmail(email);
			if (pending != null && pending.getEmailVerification()) {
				sendError(response, HttpServletResponse.SC_CONFLICT,
						"That USC email is already registered. Try logging in instead.");
				return;
			}
			boolean usernameTaken = pending == null
					? userDAO.usernameExists(username)
					: userDAO.usernameTakenByOther(username, pending.getId());
			if (usernameTaken) {
				sendError(response, HttpServletResponse.SC_CONFLICT, "That username is already taken.");
				return;
			}

			int userID;
			if (pending == null) {
				// Hashing happens in register(). Privileges stay at their ordinary database defaults.
				userID = userDAO.register(firstName, lastName, username, email, password, userType, null);
			} else {
				userID = pending.getId();
				userDAO.replacePendingDetails(userID, firstName, lastName, username, password, userType);
			}
			// The account has to enter the 6-digit code from this email before it can log in.
			// (Signing up twice within a minute keeps the code that was just sent.)
			User created = userDAO.getById(userID);
			if (created != null && !(pending != null && verificationDAO.sentRecently(userID))) {
				EmailVerification.sendNewCode(created);
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("registered", true);
			body.put("email", email);
			sendJson(response, HttpServletResponse.SC_CREATED, body);
		} catch (SQLException e) {
			if (e.getErrorCode() == 1062) { // another registration used the same details a moment ago
				sendError(response, HttpServletResponse.SC_CONFLICT, "That username or USC email is already registered.");
				return;
			}
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

// helpers

	private static JsonObject readJson(HttpServletRequest request) throws IOException {
		if (request.getCharacterEncoding() == null) {
			request.setCharacterEncoding("UTF-8");
		}
		try (Reader reader = request.getReader()) {
			JsonElement json = JsonParser.parseReader(reader);
			return json.isJsonObject() ? json.getAsJsonObject() : null;
		} catch (JsonParseException | IllegalStateException e) {
			return null;
		}
	}

	private static String stringOrNull(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
			return null;
		}
		return value.getAsString();
	}

	private static String trimmedString(JsonElement value) {
		String text = stringOrNull(value);
		return text == null ? null : text.trim();
	}

	private void sendJson(HttpServletResponse response, int status, Object body) throws IOException {
		response.setStatus(status);
		response.setHeader("Cache-Control", "no-store");
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(gson.toJson(body));
	}

	private void sendError(HttpServletResponse response, int status, String message) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", message);
		sendJson(response, status, body);
	}
}
