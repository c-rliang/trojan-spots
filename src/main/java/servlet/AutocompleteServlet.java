package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import service.AutocompleteService;
import service.LocationTrie;

/*
 * Search box autocomplete (no login needed):
 *   GET /api/autocomplete?q=lea          -> {"suggestions": [{"locationID", "locationName"}, ...]}
 *   GET /api/autocomplete?q=lea&limit=3  at most 3 (default 5, up to 10)
 *
 * Matches any word of a name that starts with q, ignoring case (service.LocationTrie).
 * An empty q gives no suggestions. Errors come back as {"error": "..."} with a 4xx/5xx status.
 */
@WebServlet("/api/autocomplete")
public class AutocompleteServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private static final int DEFAULT_LIMIT = 5;
	private static final int MAX_LIMIT = 10;
	private static final int MAX_QUERY_LENGTH = 100;

	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		String q = request.getParameter("q");
		q = q == null ? "" : q.trim();
		if (q.length() > MAX_QUERY_LENGTH) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "q is too long.");
			return;
		}
		int limit = DEFAULT_LIMIT;
		String limitParam = request.getParameter("limit");
		if (limitParam != null) {
			try {
				limit = Math.max(1, Math.min(MAX_LIMIT, Integer.parseInt(limitParam.trim())));
			} catch (NumberFormatException e) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, "limit must be a whole number.");
				return;
			}
		}

		try {
			List<Map<String, Object>> list = new ArrayList<>();
			for (LocationTrie.Suggestion s : AutocompleteService.suggest(q, limit)) {
				Map<String, Object> item = new LinkedHashMap<>();
				item.put("locationID", s.getLocationID());
				item.put("locationName", s.getLocationName());
				list.add(item);
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("suggestions", list);
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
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
