package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Unit tests for the autocomplete Trie. No database needed.
class LocationTrieTest {

	private LocationTrie trie;

	@BeforeEach
	void setUp() {
		trie = new LocationTrie();
		trie.insert(1, "Ministry of Coffee");
		trie.insert(2, "Leavey Library");
		trie.insert(3, "Doheny Memorial Library");
		trie.insert(4, "Wallis Annenberg Hall");
		trie.insert(5, "Seeds Marketplace");
		trie.insert(6, "Parkside Restaurant & Grill");
	}

	private List<String> names(String prefix, int limit) {
		List<String> names = new ArrayList<>();
		for (LocationTrie.Suggestion s : trie.search(prefix, limit)) {
			names.add(s.getLocationName());
		}
		return names;
	}

	@Test
	@DisplayName("Finds names by the start of their first word, ignoring case")
	void prefixOfName() {
		assertEquals(Arrays.asList("Leavey Library"), names("LEA", 5));
		assertEquals(Arrays.asList("Ministry of Coffee"), names("ministry", 5));
	}

	@Test
	@DisplayName("Finds names by the start of a later word")
	void prefixOfLaterWord() {
		assertEquals(Arrays.asList("Doheny Memorial Library", "Leavey Library"), names("lib", 5));
		assertEquals(Arrays.asList("Ministry of Coffee"), names("cof", 5));
	}

	@Test
	@DisplayName("Doesn't match the middle of a word")
	void noMiddleOfWord() {
		assertTrue(names("brary", 5).isEmpty());
		assertTrue(names("xyz", 5).isEmpty());
	}

	@Test
	@DisplayName("Multi-word prefixes and extra spaces work")
	void multiWordPrefix() {
		assertEquals(Arrays.asList("Leavey Library"), names("  leavey   li ", 5));
		assertEquals(Arrays.asList("Parkside Restaurant & Grill"), names("restaurant &", 5));
	}

	@Test
	@DisplayName("Each location appears once, and the limit is respected")
	void noDuplicatesAndLimit() {
		trie.insert(7, "Library Lounge"); // matches "l" on two words
		List<String> all = names("l", 10);
		assertEquals(all.size(), all.stream().distinct().count());
		assertEquals(2, names("l", 2).size());
	}

	@Test
	@DisplayName("Empty prefix gives nothing; size counts locations")
	void emptyPrefixAndSize() {
		assertTrue(names("", 5).isEmpty());
		assertTrue(names("   ", 5).isEmpty());
		assertEquals(6, trie.size());
	}
}
