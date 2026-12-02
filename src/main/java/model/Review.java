package model;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class Review {
	private int reviewID;
	private int userID;
	private int locationID;
	private int starRating;
	private String reviewText;
	private Timestamp postedTime;
	private Timestamp updatedTime;

	// Filled in by joins so the page can show them without extra lookups
	private String username;
	private String locationName;

	public Review() {}

	public int getReviewID() { return reviewID; }
	public void setReviewID(int reviewID) { this.reviewID = reviewID; }

	public int getUserID() { return userID; }
	public void setUserID(int userID) { this.userID = userID; }

	public int getLocationID() { return locationID; }
	public void setLocationID(int locationID) { this.locationID = locationID; }

	public int getStarRating() { return starRating; }
	public void setStarRating(int starRating) { this.starRating = starRating; }

	public String getReviewText() { return reviewText; }
	public void setReviewText(String reviewText) { this.reviewText = reviewText; }

	public Timestamp getPostedTime() { return postedTime; }
	public void setPostedTime(Timestamp postedTime) { this.postedTime = postedTime; }

	public Timestamp getUpdatedTime() { return updatedTime; }
	public void setUpdatedTime(Timestamp updatedTime) { this.updatedTime = updatedTime; }

	public String getUsername() { return username; }
	public void setUsername(String username) { this.username = username; }

	public String getLocationName() { return locationName; }
	public void setLocationName(String locationName) { this.locationName = locationName; }

	// Used before allowing an edit or delete (see Detailed Design: belongsToUser)
	public boolean belongsToUser(int userID) { return this.userID == userID; }

	// True when the review was changed after it was first posted
	public boolean isEdited() {
		return postedTime != null && updatedTime != null
				&& updatedTime.getTime() - postedTime.getTime() > 1000;
	}

}
