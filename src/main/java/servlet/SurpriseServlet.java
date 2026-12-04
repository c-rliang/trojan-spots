package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import com.google.gson.Gson;

import dao.LocationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Location;
import service.RankingService;

/*
 * "Surprise Me" on the Explore page (no login needed):
 *   GET /api/surprise  -> {"locationID", "locationName", "probability"}
 *
 * Picks one spot at random, weighted by its average rating (see service.RankingService), so better
 * rated spots are more likely. "probability" is the chance this spot had of being picked.
 *
 * Takes the same optional filters as GET /api/locations (q, type, feature, minRating), so it only
 * picks from the spots on the map, plus:
 *   exclude=3   leave this spot out (the previous pick), unless it's the only one left
 *
 * Errors come back as {"error": "..."} with a 4xx/5xx status.
 */
@WebServlet("/api/surprise")
public class SurpriseServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final LocationDAO locationDAO = new LocationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		List<String> types = listParam(request, "type");
		List<String> features = listParam(request, "feature");
		if (!LocationDAO.ALLOWED_TYPES.containsAll(types) || !LocationDAO.ALLOWED_FEATURES.containsAll(features)) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Unknown type or feature.");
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
		Integer exclude = parseInt(request.getParameter("exclude"));

		try {
			List<Location> spots = new ArrayList<>(locationDAO.search(types, features, minRating, nameQuery));
			if (exclude != null && spots.size() > 1) {
				spots.removeIf(loc -> loc.getLocationID() == exclude);
			}

			RankingService.Pick pick = RankingService.pick(spots, ThreadLocalRandom.current());
			if (pick == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "No spots match these filters.");
				return;
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("locationID", pick.getLocation().getLocationID());
			body.put("locationName", pick.getLocation().getLocationName());
			body.put("probability", pick.getProbability());
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	// ---------- helpers ----------

	private static List<String> listParam(HttpServletRequest request, String name) {
		String[] values = request.getParameterValues(name);
		return values == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(values));
	}

	private static String trimToNull(String s) {
		if (s == null) {
			return null;
		}
		s = s.trim();
		return s.isEmpty() ? null : s;
	}

	private static Integer parseInt(String s) {
		try {
			return s == null ? null : Integer.valueOf(s.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Double parseDouble(String s) {
		try {
			return Double.valueOf(s);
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
