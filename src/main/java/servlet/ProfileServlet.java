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
import model.User;
import service.AccountService;
import util.PasswordUtil;
import util.SessionUser;

/*
 * Account Settings on the profile page (logged in; JSON in and out):
 *   PUT /api/profile           {"username": "new_name"}             change username
 *                              {"profilePictureURL": "https://..."}  set the picture (null or "" removes it)
 *                              Either field or both. -> {"user": {...same fields as GET /api/me...}}
 *   PUT /api/profile/password  {"currentPassword": "...", "newPassword": "..."}  -> {"changed": true}
 * Errors come back as {"error": "..."}: 400 invalid, 401 not logged in, 403 wrong current password,
 * 409 username taken, 415 not JSON.
 */
@WebServlet({ "/api/profile", "/api/profile/password" })
public class ProfileServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final UserDAO userDAO = new UserDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer userID = SessionUser.id(request);
		if (userID == null) {
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to change your account.");
			return;
		}
		// Only JSON is accepted, so a plain form on another site can't change someone's account
		String contentType = request.getContentType();
		if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
			sendError(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Send the changes as JSON.");
			return;
		}
		JsonObject json = readJson(request);
		if (json == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "The request body must be a JSON object.");
			return;
		}
		try {
			if (request.getServletPath().equals("/api/profile/password")) {
				changePassword(request, response, userID, json);
			} else {
				updateProfile(request, response, userID, json);
			}
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	private void updateProfile(HttpServletRequest request, HttpServletResponse response, int userID, JsonObject json)
			throws IOException, SQLException {
		boolean hasUsername = json.has("username");
		boolean hasPicture = json.has("profilePictureURL");
		if (!hasUsername && !hasPicture) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Nothing to change.");
			return;
		}

		// Check everything first, so a bad picture link doesn't leave a half-saved change
		String username = null;
		if (hasUsername) {
			username = stringOrNull(json.get("username"));
			username = username == null ? null : username.trim();
			String problem = AccountService.validateUsername(username);
			if (problem != null) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
				return;
			}
			if (userDAO.usernameTakenByOther(username, userID)) {
				sendError(response, HttpServletResponse.SC_CONFLICT, "That username is already taken.");
				return;
			}
		}
		String picture = null;
		if (hasPicture) {
			picture = stringOrNull(json.get("profilePictureURL"));
			picture = (picture == null || picture.isBlank()) ? null : picture.trim();
			String problem = picture == null ? null : AccountService.validatePictureURL(picture);
			if (problem != null) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
				return;
			}
		}

		if (hasUsername) {
			try {
				userDAO.updateUsername(userID, username);
			} catch (SQLException e) {
				if (e.getErrorCode() == 1062) { // someone else took it a moment ago
					sendError(response, HttpServletResponse.SC_CONFLICT, "That username is already taken.");
					return;
				}
				throw e;
			}
		}
		if (hasPicture) {
			userDAO.updateProfilePicture(userID, picture);
		}

		User updated = userDAO.getById(userID);
		if (updated == null) {
			SessionUser.logOut(request);
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "This account no longer exists.");
			return;
		}
		SessionUser.update(request, updated);
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("user", CurrentUserServlet.toJson(updated));
		sendJson(response, HttpServletResponse.SC_OK, body);
	}

	private void changePassword(HttpServletRequest request, HttpServletResponse response, int userID, JsonObject json)
			throws IOException, SQLException {
		String current = stringOrNull(json.get("currentPassword"));
		String next = stringOrNull(json.get("newPassword"));
		if (current == null || current.isEmpty()) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Please enter your current password.");
			return;
		}
		String problem = AccountService.validatePassword(next);
		if (problem != null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
			return;
		}
		User user = userDAO.getById(userID); // the stored hash, not the copy in the session
		if (user == null) {
			SessionUser.logOut(request);
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "This account no longer exists.");
			return;
		}
		if (!PasswordUtil.verify(current, user.getPassword())) {
			sendError(response, HttpServletResponse.SC_FORBIDDEN, "Your current password is incorrect.");
			return;
		}
		if (current.equals(next)) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Your new password must be different from your current one.");
			return;
		}
		userDAO.updatePassword(userID, next);
		request.changeSessionId(); // new session ID after a password change
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("changed", true);
		sendJson(response, HttpServletResponse.SC_OK, body);
	}

	// ---------- helpers ----------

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

	// The text of a JSON string value; null for JSON null, a missing value, or anything that isn't a string
	private static String stringOrNull(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
			return null;
		}
		return value.getAsString();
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
