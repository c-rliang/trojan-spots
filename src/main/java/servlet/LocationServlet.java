package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;

import dao.LocationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Location;
import model.OpeningHours;

/*
 * Locations API for the Explore map (read only, no login needed; all responses are JSON):
 *   GET /api/locations                 -> {"locations": [...]}  every location, best rated first
 *   GET /api/locations?locationID=3    -> {"location": {...}}   one location, or 404
 *
 * Optional filters for the list (combine freely):
 *   q=leavey              name contains this text
 *   type=Cafe             repeat for several types; a location matches if it has ANY of them
 *   feature=Wi-Fi         repeat for several features; a location must have ALL of them
 *   minRating=4           average rating is at least this (0 to 5)
 * Allowed type/feature values are the standard tags in model.LocationTag (also served by GET /api/tags).
 *
 * Errors come back as {"error": "..."} with a 4xx/5xx status.
 */
@WebServlet("/api/locations")
public class LocationServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final LocationDAO locationDAO = new LocationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		try {
			String idParam = request.getParameter("locationID");
			if (idParam != null) {
				Integer locationID = parseInt(idParam);
				if (locationID == null) {
					sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID must be a whole number.");
					return;
				}
				Location location = locationDAO.getById(locationID);
				if (location == null) {
					sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
					return;
				}
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("location", toJson(location));
				sendJson(response, HttpServletResponse.SC_OK, body);
				return;
			}

			List<String> types = listParam(request, "type");
			if (!LocationDAO.ALLOWED_TYPES.containsAll(types)) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST,
						"type must be one of: " + String.join(", ", LocationDAO.ALLOWED_TYPES) + ".");
				return;
			}
			List<String> features = listParam(request, "feature");
			if (!LocationDAO.ALLOWED_FEATURES.containsAll(features)) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST,
						"feature must be one of: " + String.join(", ", LocationDAO.ALLOWED_FEATURES) + ".");
				return;
			}
			Double minRating = null;
			String ratingParam = trimToNull(request.getParameter("minRating"));
			if (ratingParam != null) {
				minRating = parseDouble(ratingParam);
				if (minRating == null || minRating < 0 || minRating > 5) {
					sendError(response, HttpServletResponse.SC_BAD_REQUEST, "minRating must be a number from 0 to 5.");
					return;
				}
			}
			String nameQuery = trimToNull(request.getParameter("q"));

			List<Map<String, Object>> list = new ArrayList<>();
			for (Location location : locationDAO.search(types, features, minRating, nameQuery)) {
				list.add(toJson(location));
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("locations", list);
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	// ---------- JSON helpers ----------

	// Field names match model.Location. createdTime is milliseconds since 1970 so JavaScript can do new Date(ms).
	static Map<String, Object> toJson(Location loc) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("locationID", loc.getLocationID());
		m.put("locationName", loc.getLocationName());
		m.put("address", loc.getAddress());
		m.put("city", loc.getCity());
		m.put("state", loc.getState());
		m.put("zipcode", loc.getZipcode());
		m.put("latitude", loc.getLatitude());
		m.put("longitude", loc.getLongitude());
		m.put("locationTypes", loc.getLocationTypes());
		m.put("features", loc.getFeatures());
		m.put("imageURL", loc.getImageURL());
		m.put("imageCredit", loc.getImageCredit());
		m.put("imageSourceURL", loc.getImageSourceURL());
		m.put("averageRating", loc.getAverageRating());
		m.put("reviewCount", loc.getReviewCount());
		m.put("description", loc.getDescription());
		List<Map<String, Object>> hours = new ArrayList<>();
		for (OpeningHours h : loc.getHours()) {
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("dayOfWeek", h.getDayOfWeek());
			row.put("openTime", h.getOpenTime());
			row.put("closeTime", h.getCloseTime());
			hours.add(row);
		}
		m.put("hours", hours);
		m.put("createdTime", loc.getCreatedTime() == null ? null : loc.getCreatedTime().getTime());
		return m;
	}

	// All non-blank values of a parameter that may be repeated, e.g. ?type=Cafe&type=Study%20Spot
	private static List<String> listParam(HttpServletRequest request, String name) {
		List<String> values = new ArrayList<>();
		String[] raw = request.getParameterValues(name);
		if (raw != null) {
			for (String value : raw) {
				String trimmed = trimToNull(value);
				if (trimmed != null && !values.contains(trimmed)) {
					values.add(trimmed);
				}
			}
		}
		return values;
	}

	private static String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private static Integer parseInt(String value) {
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Double parseDouble(String value) {
		try {
			double d = Double.parseDouble(value.trim());
			return Double.isFinite(d) ? d : null;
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
}
