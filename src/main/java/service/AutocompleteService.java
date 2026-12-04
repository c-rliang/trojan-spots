package service;

import java.sql.SQLException;
import java.util.List;

import dao.LocationDAO;
import model.Location;

/*
 * Keeps a LocationTrie of every location name for search autocomplete.
 *
 * util.BackgroundTasks calls rebuild() every few minutes, so new or renamed spots show up without a
 * restart. rebuild() fills a brand-new trie and then swaps the volatile reference, so request threads
 * reading the old trie are never disturbed, and they see the new one only once it's complete.
 */
public final class AutocompleteService {

	private static final LocationDAO locationDAO = new LocationDAO();
	private static volatile LocationTrie trie = null; // null until the first build

	private AutocompleteService() {}

	/** Builds a new trie from the database and swaps it in. Returns the number of locations. */
	public static int rebuild() throws SQLException {
		List<Location> locations = locationDAO.search(null, null, null, null);
		LocationTrie next = new LocationTrie();
		for (Location loc : locations) {
			next.insert(loc.getLocationID(), loc.getLocationName());
		}
		trie = next;
		return next.size();
	}

	/** Suggestions for this prefix; builds the trie first if the background thread hasn't yet */
	public static List<LocationTrie.Suggestion> suggest(String prefix, int limit) throws SQLException {
		LocationTrie current = trie;
		if (current == null) {
			rebuild();
			current = trie;
		}
		return current.search(prefix, limit);
	}
}
