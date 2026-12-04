package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonObject;

import dao.ReportDAO;
import dao.ReviewDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Review;
import util.Json;
import util.SessionUser;

/*
 * Reporting reviews (Testing Plan #8):
 *   POST   /api/reports               body {reviewID, reason, details?}  (logged in, not your own review)
 *          reason is one of ReportDAO.REASONS; details is optional, up to 300 characters
 *          201 -> {"reported": true}   409 -> already reported by you
 *   GET    /api/reports                                                  (admin) -> {"reports": [...]}
 *   DELETE /api/reports?reviewID=7                                       (admin) dismiss that review's reports
 * To remove a reported review, admins use DELETE /api/reviews?reviewID=7; its reports go with it.
 */
@WebServlet("/api/reports")
public class ReportServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;
	private static final int DETAILS_MAX = 300;

	private final ReportDAO reportDAO = new ReportDAO();
	private final ReviewDAO reviewDAO = new ReviewDAO();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!checkAdmin(request, response)) {
			return;
		}
		try {
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("reports", reportDAO.getAll());
			Json.send(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			Json.serverError(response, e);
		}
	}

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer userID = SessionUser.id(request);
		if (userID == null) {
			Json.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to report a review.");
			return;
		}
		JsonObject json = Json.read(request);
		if (json == null) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Request body must be JSON.");
			return;
		}
		Integer reviewID = Json.integer(json, "reviewID");
		String reason = Json.string(json, "reason");
		String details = Json.string(json, "details");
		if (reviewID == null) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "reviewID is required.");
			return;
		}
		if (!ReportDAO.REASONS.contains(reason)) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Please choose why you're reporting this review.");
			return;
		}
		if (details != null && details.isEmpty()) {
			details = null;
		}
		if (details != null && details.codePointCount(0, details.length()) > DETAILS_MAX) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Please keep the details under " + DETAILS_MAX + " characters.");
			return;
		}
		try {
			Review review = reviewDAO.getById(reviewID);
			if (review == null) {
				Json.error(response, HttpServletResponse.SC_NOT_FOUND, "Review not found.");
				return;
			}
			if (review.belongsToUser(userID)) {
				Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "You can't report your own review.");
				return;
			}
			try {
				reportDAO.add(reviewID, userID, reason, details);
			} catch (SQLException e) {
				if (e.getErrorCode() == 1062) {
					Json.error(response, HttpServletResponse.SC_CONFLICT, "You've already reported this review. Thanks!");
					return;
				}
				throw e;
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("reported", true);
			Json.send(response, HttpServletResponse.SC_CREATED, body);
		} catch (SQLException e) {
			Json.serverError(response, e);
		}
	}

	@Override
	protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!checkAdmin(request, response)) {
			return;
		}
		Integer reviewID = Json.parseInt(request.getParameter("reviewID"));
		if (reviewID == null) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "reviewID is required.");
			return;
		}
		try {
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("dismissed", reportDAO.dismissForReview(reviewID));
			Json.send(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			Json.serverError(response, e);
		}
	}

	// Same messages as the other admin endpoints, which admin.js relies on
	private static boolean checkAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (SessionUser.id(request) == null) {
			Json.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in.");
			return false;
		}
		if (!SessionUser.isAdmin(request)) {
			Json.error(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
			return false;
		}
		return true;
	}
}
