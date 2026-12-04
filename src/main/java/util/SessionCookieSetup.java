package util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.annotation.WebListener;

/*
 * Runs once when the app starts. Marks the login cookie (JSESSIONID) SameSite=Lax, so the browser
 * doesn't send it along when another website submits a form to Trojan Spots. Without this, a page
 * elsewhere could post a review or a location request as whoever is logged in (in browsers that
 * don't apply Lax by default, such as Firefox and Safari).
 */
@WebListener
public class SessionCookieSetup implements ServletContextListener {

	@Override
	public void contextInitialized(ServletContextEvent event) {
		SessionCookieConfig cookie = event.getServletContext().getSessionCookieConfig();
		cookie.setHttpOnly(true); // page scripts can't read it
		cookie.setAttribute("SameSite", "Lax");
	}
}
