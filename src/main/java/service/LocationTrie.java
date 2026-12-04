package service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/*
 * A Trie (prefix tree) of location names for search autocomplete.
 *
 * Each node is one character; following the characters of a prefix from the root leads to the node
 * whose subtree holds every name starting with that prefix. Looking up a prefix of length p costs
 * O(p), however many locations there are, and then we only visit the matching subtree.
 *
 * Every word of a name is inserted, not just the start, so "lib" finds "Leavey Library" and
 * "Doheny Memorial Library". Matching ignores upper/lower case and extra spaces. Children are kept
 * in a TreeMap, so suggestions come out in alphabetical order (shorter completions first).
 *
 * Build a trie, then only read it: AutocompleteService builds a new one in the background and swaps
 * it in, so a trie is never changed while request threads are reading it.
 */
public class LocationTrie {

	/** One autocomplete result */
	public static final class Suggestion {
		private final int locationID;
		private final String locationName;

		public Suggestion(int locationID, String locationName) {
			this.locationID = locationID;
			this.locationName = locationName;
		}

		public int getLocationID() { return locationID; }
		public String getLocationName() { return locationName; }
	}

	private static final class Node {
		final TreeMap<Character, Node> children = new TreeMap<>();
		final List<Suggestion> endsHere = new ArrayList<>(); // names whose key ends at this node
	}

	private final Node root = new Node();
	private int size = 0;

	/** "  Leavey   LIBRARY " -> "leavey library" */
	static String normalize(String text) {
		return text == null ? "" : text.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}

	/** Adds a location under its full name and under each later word of its name */
	public void insert(int locationID, String locationName) {
		String name = normalize(locationName);
		if (name.isEmpty()) {
			return;
		}
		Suggestion suggestion = new Suggestion(locationID, locationName.trim());
		for (int start = 0; start < name.length(); start++) {
			boolean wordStart = start == 0 || name.charAt(start - 1) == ' ';
			if (wordStart && name.charAt(start) != ' ') {
				insertKey(name.substring(start), suggestion);
			}
		}
		size++;
	}

	private void insertKey(String key, Suggestion suggestion) {
		Node node = root;
		for (char c : key.toCharArray()) {
			node = node.children.computeIfAbsent(c, unused -> new Node());
		}
		node.endsHere.add(suggestion);
		// Names sharing a key (e.g. "library" for two libraries) come out alphabetically
		node.endsHere.sort(BY_NAME);
	}

	private static final Comparator<Suggestion> BY_NAME =
			Comparator.comparing(s -> s.getLocationName().toLowerCase(Locale.ROOT));

	/** Up to limit locations with a word starting with this prefix (each location at most once) */
	public List<Suggestion> search(String prefix, int limit) {
		String key = normalize(prefix);
		List<Suggestion> results = new ArrayList<>();
		if (key.isEmpty() || limit <= 0) {
			return results;
		}
		// Walk down the tree, one character at a time
		Node node = root;
		for (char c : key.toCharArray()) {
			node = node.children.get(c);
			if (node == null) {
				return results; // nothing starts with this prefix
			}
		}
		// Collect everything below, keyed by ID so a name matched on two words appears once
		Map<Integer, Suggestion> found = new LinkedHashMap<>();
		collect(node, found, limit);
		results.addAll(found.values());
		return results;
	}

	// Depth-first: this node's names, then each child in alphabetical order
	private void collect(Node node, Map<Integer, Suggestion> found, int limit) {
		for (Suggestion s : node.endsHere) {
			if (found.size() >= limit) {
				return;
			}
			found.putIfAbsent(s.getLocationID(), s);
		}
		for (Node child : node.children.values()) {
			if (found.size() >= limit) {
				return;
			}
			collect(child, found, limit);
		}
	}

	/** Number of locations inserted */
	public int size() {
		return size;
	}
}
