package util;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/*
 * Makes browsers check with the server before reusing a saved copy of a page, script or
 * stylesheet. Without this, a browser can keep showing an old profile.html for hours after it
 * changes, and an old page running with a new script breaks (it showed the "Evelyn" placeholder).
 * The check is cheap: if the file hasn't changed, the server answers "304 Not Modified" and the
 * saved copy is used. Photos and icons are still cached as usual.
 */
@WebFilter(urlPatterns = { "*.html", "*.js", "*.css" })
public class NoCacheFilter extends HttpFilter {
	private static final long serialVersionUID = 1L;

	@Override
	protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		response.setHeader("Cache-Control", "no-cache");
		chain.doFilter(request, response);
	}
}
