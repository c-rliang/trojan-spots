package servlet;

import java.io.BufferedReader;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dao.LocationDAO;
import dao.ReviewDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import model.Location;
import model.Review;
import model.User;
import service.ReviewService;

/*
 * Reviews API (all responses are JSON):
 *   GET    /api/reviews?locationID=3&sort=newest|highest|lowest  -> a location's reviews + average (anyone)
 *   GET    /api/reviews?mine=true                                -> the logged-in user's reviews (profile page)
 *   POST   /api/reviews                  body {locationID, starRating, reviewText}  (logged in)
 *   PUT    /api/reviews?reviewID=7       body {starRating, reviewText}              (author only)
 *   DELETE /api/reviews?reviewID=7                                                  (author or admin)
 * Errors come back as {"error": "..."} with a 4xx/5xx status.
 */
@WebServlet("/api/reviews")
public class ReviewServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final ReviewDAO reviewDAO = new ReviewDAO();
	private final LocationDAO locationDAO = new LocationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer currentUserID = currentUserID(request);
		try {
			if ("true".equalsIgnoreCase(request.getParameter("all"))) {
				if (currentUserID == null) {
					sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in.");
					return;
				}
				if (!isAdmin(request)) {
					sendError(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
					return;
				}
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("reviews", toJsonList(reviewDAO.getAll(), currentUserID));
				sendJson(response, HttpServletResponse.SC_OK, body);
				return;
			}
			if ("true".equals(request.getParameter("mine"))) {
				if (currentUserID == null) {
					sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to see your reviews.");
					return;
				}
				List<Review> mine = reviewDAO.getByUser(currentUserID);
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("reviews", toJsonList(mine, currentUserID));
				sendJson(response, HttpServletResponse.SC_OK, body);
				return;
			}

			Integer locationID = parseInt(request.getParameter("locationID"));
			if (locationID == null) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID is required.");
				return;
			}
			String sort = request.getParameter("sort");
			if (sort == null || sort.isEmpty()) {
				sort = ReviewService.SORT_NEWEST;
			} else if (!ReviewService.isValidSort(sort)) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, "sort must be newest, highest or lowest.");
				return;
			}
			Location location = locationDAO.getById(locationID);
			if (location == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
				return;
			}
			List<Review> reviews = ReviewService.sort(reviewDAO.getByLocation(locationID), sort);
			sendJson(response, HttpServletResponse.SC_OK, locationSummary(location, reviews, sort, currentUserID));
		} catch (SQLException e) {
			serverError(response, e);
		}
	}

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer currentUserID = currentUserID(request);
		if (currentUserID == null) {
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to write a review.");
			return;
		}
		JsonObject json = readJson(request);
		if (json == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Request body must be JSON.");
			return;
		}
		Integer locationID = jsonInt(json, "locationID");
		Integer starRating = jsonInt(json, "starRating");
		String reviewText = jsonString(json, "reviewText");
		if (locationID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID is required.");
			return;
		}
		String problem = ReviewService.validate(starRating, reviewText);
		if (problem != null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
			return;
		}
		try {
			if (locationDAO.getById(locationID) == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
				return;
			}
			int reviewID = reviewDAO.add(currentUserID, locationID, starRating, ReviewService.cleanText(reviewText));
			sendSaved(response, HttpServletResponse.SC_CREATED, reviewID, currentUserID);
		} catch (SQLException e) {
			serverError(response, e);
		}
	}

	@Override
	protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer currentUserID = currentUserID(request);
		if (currentUserID == null) {
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to edit a review.");
			return;
		}
		Integer reviewID = parseInt(request.getParameter("reviewID"));
		JsonObject json = readJson(request);
		if (reviewID == null || json == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "reviewID and a JSON body are required.");
			return;
		}
		Integer starRating = jsonInt(json, "starRating");
		String reviewText = jsonString(json, "reviewText");
		String problem = ReviewService.validate(starRating, reviewText);
		if (problem != null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
			return;
		}
		try {
			Review existing = reviewDAO.getById(reviewID);
			if (existing == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Review not found.");
				return;
			}
			if (!existing.belongsToUser(currentUserID)) {
				sendError(response, HttpServletResponse.SC_FORBIDDEN, "You can only edit your own reviews.");
				return;
			}
			reviewDAO.update(reviewID, currentUserID, starRating, ReviewService.cleanText(reviewText));
			sendSaved(response, HttpServletResponse.SC_OK, reviewID, currentUserID);
		} catch (SQLException e) {
			serverError(response, e);
		}
	}

	@Override
	protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer currentUserID = currentUserID(request);
		if (currentUserID == null) {
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to delete a review.");
			return;
		}
		Integer reviewID = parseInt(request.getParameter("reviewID"));
		if (reviewID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "reviewID is required.");
			return;
		}
		try {
			Review existing = reviewDAO.getById(reviewID);
			if (existing == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Review not found.");
				return;
			}
			boolean admin = isAdmin(request);
			if (!existing.belongsToUser(currentUserID) && !admin) {
				sendError(response, HttpServletResponse.SC_FORBIDDEN, "You can only delete your own reviews.");
				return;
			}
			reviewDAO.delete(reviewID, currentUserID, admin);
			Location location = locationDAO.getById(existing.getLocationID());
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("deleted", true);
			body.put("locationID", existing.getLocationID());
			body.put("averageRating", location == null ? 0.0 : location.getAverageRating());
			body.put("reviewCount", location == null ? 0 : location.getReviewCount());
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			serverError(response, e);
		}
	}

	// ---------- session helpers ----------

	/*
	 * The login servlet is expected to store the logged-in User as session attribute "user"
	 * (what UserDAO.login returns). A plain Integer "userID" attribute also works.
	 */
	static Integer currentUserID(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return null;
		}
		Object user = session.getAttribute("user");
		if (user instanceof User) {
			return ((User) user).getId();
		}
		Object id = session.getAttribute("userID");
		return (id instanceof Integer) ? (Integer) id : null;
	}

	static boolean isAdmin(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return false;
		}
		Object user = session.getAttribute("user");
		if (user instanceof User) {
			return ((User) user).getAdminStatus();
		}
		return Boolean.TRUE.equals(session.getAttribute("adminStatus"))
				|| Boolean.TRUE.equals(session.getAttribute("isAdmin"));
	}

	// ---------- JSON helpers ----------

	private Map<String, Object> locationSummary(Location location, List<Review> reviews, String sort, Integer currentUserID) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("locationID", location.getLocationID());
		body.put("locationName", location.getLocationName());
		body.put("averageRating", ReviewService.averageRating(reviews));
		body.put("reviewCount", reviews.size());
		body.put("sort", sort);
		body.put("loggedIn", currentUserID != null);
		body.put("maxCharacters", ReviewService.MAX_REVIEW_CHARACTERS);
		body.put("reviews", toJsonList(reviews, currentUserID));
		return body;
	}

	private void sendSaved(HttpServletResponse response, int status, int reviewID, int currentUserID)
			throws SQLException, IOException {
		Review saved = reviewDAO.getById(reviewID);
		if (saved == null) {
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Review could not be saved.");
			return;
		}
		Location location = locationDAO.getById(saved.getLocationID());
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("review", toJson(saved, currentUserID));
		body.put("averageRating", location == null ? 0.0 : location.getAverageRating());
		body.put("reviewCount", location == null ? 0 : location.getReviewCount());
		sendJson(response, status, body);
	}

	private static List<Map<String, Object>> toJsonList(List<Review> reviews, Integer currentUserID) {
		List<Map<String, Object>> list = new ArrayList<>();
		for (Review r : reviews) {
			list.add(toJson(r, currentUserID));
		}
		return list;
	}

	// Timestamps are sent as milliseconds since 1970 so JavaScript can do new Date(ms)
	private static Map<String, Object> toJson(Review r, Integer currentUserID) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("reviewID", r.getReviewID());
		m.put("userID", r.getUserID());
		m.put("username", r.getUsername());
		m.put("locationID", r.getLocationID());
		m.put("locationName", r.getLocationName());
		m.put("starRating", r.getStarRating());
		m.put("reviewText", r.getReviewText());
		m.put("postedTime", r.getPostedTime() == null ? null : r.getPostedTime().getTime());
		m.put("updatedTime", r.getUpdatedTime() == null ? null : r.getUpdatedTime().getTime());
		m.put("edited", r.isEdited());
		m.put("mine", currentUserID != null && r.belongsToUser(currentUserID));
		return m;
	}

	private static JsonObject readJson(HttpServletRequest request) throws IOException {
		StringBuilder sb = new StringBuilder();
		request.setCharacterEncoding("UTF-8");
		try (BufferedReader reader = request.getReader()) {
			String line;
			while ((line = reader.readLine()) != null) {
				sb.append(line).append('\n');
			}
		}
		try {
			JsonElement el = JsonParser.parseString(sb.toString());
			return el.isJsonObject() ? el.getAsJsonObject() : null;
		} catch (JsonParseException e) {
			return null;
		}
	}

	private static Integer jsonInt(JsonObject json, String key) {
		JsonElement el = json.get(key);
		if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
			return null;
		}
		try {
			double value = el.getAsDouble();
			return (value == Math.rint(value)) ? (int) value : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static String jsonString(JsonObject json, String key) {
		JsonElement el = json.get(key);
		return (el == null || el.isJsonNull()) ? null : el.getAsString();
	}

	private static Integer parseInt(String value) {
		if (value == null) {
			return null;
		}
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void sendJson(HttpServletResponse response, int status, Object body) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(gson.toJson(body));
	}

	private void sendError(HttpServletResponse response, int status, String message) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", message);
		sendJson(response, status, body);
	}

	private void serverError(HttpServletResponse response, SQLException e) throws IOException {
		e.printStackTrace();
		sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
	}
}
