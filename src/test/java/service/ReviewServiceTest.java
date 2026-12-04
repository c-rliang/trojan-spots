package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import model.Review;

// Unit tests for the review rules (Testing Plan #6, #7, #9, #11, #18). No database needed.
class ReviewServiceTest {

	private static Review review(int id, int stars, long postedMillis) {
		Review r = new Review();
		r.setReviewID(id);
		r.setStarRating(stars);
		r.setPostedTime(new Timestamp(postedMillis));
		r.setUpdatedTime(new Timestamp(postedMillis));
		return r;
	}

	private static List<Integer> ids(List<Review> reviews) {
		List<Integer> ids = new ArrayList<>();
		for (Review r : reviews) {
			ids.add(r.getReviewID());
		}
		return ids;
	}

	// ----- #6: character limit -----

	@Test
	@DisplayName("#6 review at the character limit is accepted")
	void reviewAtLimitIsAccepted() {
		String text = "a".repeat(ReviewService.MAX_REVIEW_CHARACTERS);
		assertNull(ReviewService.validate(4, text));
	}

	@Test
	@DisplayName("#6 review over the character limit is rejected with a warning")
	void reviewOverLimitIsRejected() {
		String text = "a".repeat(ReviewService.MAX_REVIEW_CHARACTERS + 1);
		String error = ReviewService.validate(4, text);
		assertNotNull(error);
		assertTrue(error.contains("limit"), error);
	}

	@Test
	@DisplayName("#6 limit is counted in characters, not Java chars: 500 emoji are allowed, 501 are not")
	void emojiLimitCountsCharacters() {
		String smile = "😀"; // 2 Java chars, 1 character
		assertNull(ReviewService.validate(5, smile.repeat(ReviewService.MAX_REVIEW_CHARACTERS)));
		assertNotNull(ReviewService.validate(5, smile.repeat(ReviewService.MAX_REVIEW_CHARACTERS + 1)));
	}

	@Test
	@DisplayName("#6 surrounding spaces do not count toward the limit")
	void whitespaceIsTrimmed() {
		String text = "  " + "b".repeat(ReviewService.MAX_REVIEW_CHARACTERS) + "\n\n";
		assertNull(ReviewService.validate(3, text));
	}

	// ----- #7: special characters, emoji and other languages each count as one -----

	@Test
	@DisplayName("#7 plain emoji counts as one character")
	void emojiCountsAsOne() {
		assertEquals(1, ReviewService.countCharacters("😀"));
	}

	@Test
	@DisplayName("#7 emoji with skin tone and family emoji count as one character each")
	void combinedEmojiCountAsOne() {
		assertEquals(1, ReviewService.countCharacters("👍🏽"));
		assertEquals(1, ReviewService.countCharacters("👨‍👩‍👧"));
		assertEquals(1, ReviewService.countCharacters("🇺🇸"));
	}

	@Test
	@DisplayName("#7 letters from other languages count as one character each")
	void otherLanguagesCountAsOne() {
		assertEquals(2, ReviewService.countCharacters("咖啡"));     // Chinese
		assertEquals(3, ReviewService.countCharacters("카페다"));   // Korean
		assertEquals(4, ReviewService.countCharacters("café"));      // precomposed é
		assertEquals(4, ReviewService.countCharacters("café")); // e + combining accent
		assertEquals(3, ReviewService.countCharacters("日本語"));   // Japanese
		assertEquals(6, ReviewService.countCharacters("Привет"));  // Russian
	}

	@Test
	@DisplayName("#7 special characters count as one character each")
	void specialCharactersCountAsOne() {
		assertEquals(10, ReviewService.countCharacters("!@#$%^&*()"));
		assertEquals(0, ReviewService.countCharacters(""));
		assertEquals(0, ReviewService.countCharacters(null));
	}

	// ----- #9: star rating is required -----

	@Test
	@DisplayName("#9 comment with no star rating is rejected and asks for a rating")
	void missingRatingIsRejected() {
		String error = ReviewService.validate(null, "Great spot to study");
		assertEquals("Please select a star rating.", error);
	}

	@Test
	@DisplayName("#9 ratings outside 1-5 are rejected; 1 and 5 are accepted")
	void ratingRange() {
		assertNotNull(ReviewService.validate(0, "x"));
		assertNotNull(ReviewService.validate(6, "x"));
		assertNull(ReviewService.validate(1, "x"));
		assertNull(ReviewService.validate(5, "x"));
	}

	@Test
	@DisplayName("A rating with no written comment is allowed")
	void commentIsOptional() {
		assertNull(ReviewService.validate(4, null));
		assertNull(ReviewService.validate(4, "   "));
		assertNull(ReviewService.cleanText("   "));
	}

	// ----- #11: sorting -----

	private static List<Review> sample() {
		List<Review> list = new ArrayList<>();
		list.add(review(1, 3, 1_000));
		list.add(review(2, 5, 2_000));
		list.add(review(3, 1, 3_000));
		list.add(review(4, 5, 4_000));
		list.add(review(5, 4, 5_000));
		return list;
	}

	@Test
	@DisplayName("#11 newest sort shows the most recent review first")
	void sortNewest() {
		assertEquals(List.of(5, 4, 3, 2, 1), ids(ReviewService.sort(sample(), "newest")));
	}

	@Test
	@DisplayName("#11 highest sort goes best to worst (ties: newest first)")
	void sortHighest() {
		assertEquals(List.of(4, 2, 5, 1, 3), ids(ReviewService.sort(sample(), "highest")));
	}

	@Test
	@DisplayName("#11 lowest sort goes worst to best (ties: newest first)")
	void sortLowest() {
		assertEquals(List.of(3, 1, 5, 4, 2), ids(ReviewService.sort(sample(), "lowest")));
	}

	@Test
	@DisplayName("#11 unknown sort falls back to newest and the input list is not changed")
	void sortDefaultAndNoSideEffects() {
		List<Review> input = sample();
		assertEquals(List.of(5, 4, 3, 2, 1), ids(ReviewService.sort(input, null)));
		assertEquals(List.of(1, 2, 3, 4, 5), ids(input));
		assertTrue(ReviewService.isValidSort("highest"));
		assertTrue(!ReviewService.isValidSort("random"));
	}

	// ----- #18: average rating -----

	@Test
	@DisplayName("#18 ratings 3, 4, 5 average to 4.0")
	void averageOfThreeFourFive() {
		List<Review> list = List.of(review(1, 3, 0), review(2, 4, 0), review(3, 5, 0));
		assertEquals(4.0, ReviewService.averageRating(list), 0.0001);
	}

	@Test
	@DisplayName("#18 average is rounded to two decimals and is 0 with no reviews")
	void averageRoundingAndEmpty() {
		List<Review> list = List.of(review(1, 5, 0), review(2, 4, 0), review(3, 4, 0));
		assertEquals(4.33, ReviewService.averageRating(list), 0.0001);
		assertEquals(0.0, ReviewService.averageRating(new ArrayList<>()), 0.0001);
	}

	// ----- ownership (used before edit / delete) -----

	@Test
	@DisplayName("belongsToUser is true only for the author")
	void belongsToUser() {
		Review r = review(1, 4, 0);
		r.setUserID(42);
		assertTrue(r.belongsToUser(42));
		assertTrue(!r.belongsToUser(7));
	}
}
