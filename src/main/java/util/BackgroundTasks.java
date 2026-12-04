package util;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import service.AutocompleteService;
import service.TrendingService;

/*
 * Background work, started when the app starts and stopped when it stops. A pool of two threads runs
 * two periodic tasks side by side, separate from Tomcat's request threads:
 *
 *   - Trending: recount the last week's reviews and pick the top spots (service.TrendingService)
 *   - Autocomplete: rebuild the search Trie from the location names (service.AutocompleteService)
 *
 * Each runs right away and then every REFRESH_MINUTES after it finishes, so a new review or a newly
 * approved spot shows up within a couple of minutes without any request having to wait for the work.
 * Both services publish their results through a volatile reference to an object that's never changed
 * afterwards, so request threads can read while these threads write, without locks.
 */
@WebListener
public class BackgroundTasks implements ServletContextListener {

	public static final long REFRESH_MINUTES = 2;

	private ScheduledExecutorService pool;

	@Override
	public void contextInitialized(ServletContextEvent event) {
		pool = Executors.newScheduledThreadPool(2, new NamedDaemonThreads("background-task"));
		pool.scheduleWithFixedDelay(BackgroundTasks::refreshTrending, 0, REFRESH_MINUTES, TimeUnit.MINUTES);
		pool.scheduleWithFixedDelay(BackgroundTasks::rebuildAutocomplete, 0, REFRESH_MINUTES, TimeUnit.MINUTES);
	}

	// A scheduled task that throws is never run again, so both tasks catch everything and try next time

	private static void refreshTrending() {
		try {
			Map<Integer, Integer> trending = TrendingService.refresh();
			log("Trending refreshed: " + trending + " (locationID=recent reviews)");
		} catch (Exception e) {
			System.err.println("[" + Thread.currentThread().getName() + "] Could not refresh trending: " + e.getMessage());
		}
	}

	private static void rebuildAutocomplete() {
		try {
			int count = AutocompleteService.rebuild();
			log("Autocomplete trie rebuilt with " + count + " locations");
		} catch (Exception e) {
			System.err.println("[" + Thread.currentThread().getName() + "] Could not rebuild autocomplete: " + e.getMessage());
		}
	}

	private static void log(String message) {
		System.out.println("[" + Thread.currentThread().getName() + "] " + message);
	}

	@Override
	public void contextDestroyed(ServletContextEvent event) {
		if (pool != null) {
			pool.shutdownNow();
		}
	}

	// Daemon threads named background-task-1, background-task-2, so they're easy to spot in the logs
	// and never keep Tomcat from shutting down
	private static final class NamedDaemonThreads implements ThreadFactory {
		private final String prefix;
		private final AtomicInteger count = new AtomicInteger();

		NamedDaemonThreads(String prefix) {
			this.prefix = prefix;
		}

		@Override
		public Thread newThread(Runnable task) {
			Thread t = new Thread(task, prefix + "-" + count.incrementAndGet());
			t.setDaemon(true);
			return t;
		}
	}
}
