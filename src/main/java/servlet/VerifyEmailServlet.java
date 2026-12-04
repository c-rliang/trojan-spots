package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonObject;

import dao.UserDAO;
import dao.VerificationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.User;
import util.EmailVerification;
import util.Json;
import util.SessionUser;

/*
 * Email verification with a 6-digit code (verify.html calls these):
 *   POST /api/verify-email         body {"email", "code"}
 *        200 -> {"verified": true, "user": {...}}  and the user is logged in
 *        400 -> wrong code {"error", "attemptsLeft"}, or the code expired / was guessed wrong too often
 *   POST /api/verify-email/resend  body {"email"}
 *        200 -> {"sent": true}, or {"alreadyVerified": true}
 *        429 -> a code was sent less than a minute ago
 * A code works for 15 minutes and allows 5 wrong guesses (dao.VerificationDAO); then a new one is needed.
 */
@WebServlet({ "/api/verify-email", "/api/verify-email/resend" })
public class VerifyEmailServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final UserDAO userDAO = new UserDAO();
	private final VerificationDAO verificationDAO = new VerificationDAO();

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		JsonObject json = Json.read(request);
		if (json == null) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Request body must be JSON.");
			return;
		}
		String email = Json.string(json, "email");
		if (email == null || email.isEmpty()) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Please enter your USC email.");
			return;
		}
		email = email.toLowerCase(Locale.ROOT);
		try {
			if (request.getServletPath().endsWith("/resend")) {
				resend(response, email);
			} else {
				verify(request, response, email, Json.string(json, "code"));
			}
		} catch (SQLException e) {
			Json.serverError(response, e);
		}
	}

	private void verify(HttpServletRequest request, HttpServletResponse response, String email, String code)
			throws IOException, SQLException {
		if (code != null) {
			code = code.replaceAll("\\s", "");
		}
		if (code == null || !code.matches("\\d{6}")) {
			Json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Please enter the 6-digit code from the email.");
			return;
		}
		User user = userDAO.getByEmail(email);
		VerificationDAO.Result result = user == null ? VerificationDAO.Result.NO_ACCOUNT
				: verificationDAO.check(user.getId(), code);
		switch (result) {
			case VERIFIED:
			case ALREADY_VERIFIED: {
				User fresh = userDAO.getById(user.getId());
				SessionUser.logIn(request, fresh);
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("verified", true);
				body.put("user", CurrentUserServlet.toJson(fresh));
				Json.send(response, HttpServletResponse.SC_OK, body);
				return;
			}
			case WRONG_CODE: {
				int left = verificationDAO.attemptsLeft(user.getId());
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("error", "That code isn't right. You have " + left + (left == 1 ? " try" : " tries") + " left.");
				body.put("attemptsLeft", left);
				Json.send(response, HttpServletResponse.SC_BAD_REQUEST, body);
				return;
			}
			case TOO_MANY_ATTEMPTS:
				Json.error(response, HttpServletResponse.SC_BAD_REQUEST,
						"Too many wrong tries. Please send yourself a new code.");
				return;
			case EXPIRED:
				Json.error(response, HttpServletResponse.SC_BAD_REQUEST,
						"That code has expired. Please send yourself a new code.");
				return;
			case NO_ACCOUNT:
			default:
				Json.error(response, HttpServletResponse.SC_BAD_REQUEST,
						"That code isn't right. Check the email address and code.");
		}
	}

	private void resend(HttpServletResponse response, String email) throws IOException, SQLException {
		User user = userDAO.getByEmail(email);
		Map<String, Object> body = new LinkedHashMap<>();
		if (user == null) {
			Json.error(response, HttpServletResponse.SC_NOT_FOUND, "There's no account with that email. Please sign up first.");
			return;
		}
		if (user.getEmailVerification()) {
			body.put("alreadyVerified", true);
			Json.send(response, HttpServletResponse.SC_OK, body);
			return;
		}
		if (verificationDAO.sentRecently(user.getId())) {
			Json.error(response, 429, "We just sent a code. Please wait a minute before asking for another.");
			return;
		}
		EmailVerification.sendNewCode(user);
		body.put("sent", true);
		Json.send(response, HttpServletResponse.SC_OK, body);
	}
}
