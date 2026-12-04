package util;

import java.sql.SQLException;

import dao.UserDAO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import model.User;

/*
 * The one place that decides who is logged in. Every servlet reads the session through these methods.
 *
 * LoginServlet: after UserDAO.login(...) succeeds, call
 *     SessionUser.logIn(request, user);
 * It stores what the rest of the app reads:
 *     "user"        the User                  (ReviewServlet, /api/me, ...)
 *     "userID"      Integer, the user's ID    (still works on its own, e.g. after a server restart,
 *                                              because User isn't Serializable and isn't kept)
 *     "adminStatus" Boolean                   (admin checks)
 */
public final class SessionUser {

	private SessionUser() {}

	// Logs the user in. The session gets a new ID, so an ID someone else knew from before can't be reused.
	public static void logIn(HttpServletRequest request, User user) {
		if (request.getSession(false) != null) {
			request.changeSessionId();
		}
		HttpSession session = request.getSession(true);
		session.setAttribute("user", user);
		session.setAttribute("userID", user.getId());
		session.setAttribute("adminStatus", user.getAdminStatus());
	}

	// After the user's account changes (e.g. a new username), so the session shows the new details
	public static void update(HttpServletRequest request, User user) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.setAttribute("user", user);
			session.setAttribute("adminStatus", user.getAdminStatus());
		}
	}

	public static void logOut(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

	// The logged-in user's ID, or null if nobody is logged in
	public static Integer id(HttpServletRequest request) {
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

	public static boolean isAdmin(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return false;
		}
		Object user = session.getAttribute("user");
		if (user instanceof User) {
			return ((User) user).getAdminStatus();
		}
		return Boolean.TRUE.equals(session.getAttribute("adminStatus"));
	}

	// The logged-in user, or null if nobody is logged in (or the account no longer exists)
	public static User get(HttpServletRequest request) throws SQLException {
		HttpSession session = request.getSession(false);
		if (session != null && session.getAttribute("user") instanceof User) {
			return (User) session.getAttribute("user");
		}
		Integer id = id(request);
		return id == null ? null : new UserDAO().getById(id);
	}
}
