package servlet;

import java.io.IOException;
import java.io.Reader;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dao.UserDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import service.RegistrationService;

@WebServlet("/api/register")
public class RegisterServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final UserDAO userDAO = new UserDAO();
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
		String problem = RegistrationService.validate(firstName, lastName, username, email, password, confirmPassword);
		if (problem != null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
			return;
		}
		try {
			if (userDAO.usernameExists(username)) {
				sendError(response, HttpServletResponse.SC_CONFLICT, "That username is already taken.");
				return;
			}
			if (userDAO.emailExists(email)) {
				sendError(response, HttpServletResponse.SC_CONFLICT, "That USC email is already registered.");
				return;
			}
			// Hashing happens in register(). Privileges stay at their ordinary database defaults.
			userDAO.register(firstName, lastName, username, email, password, "Other", null);
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("registered", true);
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
