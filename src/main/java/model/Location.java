package model;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class Location {
	private int locationID;
	private String locationName;
	private String address;
	private String city;
	private String state;
	private String zipcode;
	private double latitude;
	private double longitude;
	private List<String> locationTypes = new ArrayList<>();
	private List<String> features = new ArrayList<>();
	private List<OpeningHours> hours = new ArrayList<>();
	private String imageURL;
	private String imageCredit;
	private String imageSourceURL;
	private double averageRating;
	private int reviewCount;
	private Timestamp createdTime;
	private String description;

	public Location() {}

	public int getLocationID() { return locationID; }
	public void setLocationID(int locationID) { this.locationID = locationID; }

	public String getLocationName() { return locationName; }
	public void setLocationName(String locationName) { this.locationName = locationName; }

	public String getAddress() { return address; }
	public void setAddress(String address) { this.address = address; }

	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }

	public String getState() { return state; }
	public void setState(String state) { this.state = state; }

	public String getZipcode() { return zipcode; }
	public void setZipcode(String zipcode) { this.zipcode = zipcode; }

	public double getLatitude() { return latitude; }
	public void setLatitude(double latitude) { this.latitude = latitude; }

	public double getLongitude() { return longitude; }
	public void setLongitude(double longitude) { this.longitude = longitude; }

	public List<String> getLocationTypes() { return locationTypes; }
	public void setLocationTypes(List<String> locationTypes) { this.locationTypes = locationTypes; }

	public List<String> getFeatures() { return features; }
	public void setFeatures(List<String> features) { this.features = features; }

	public List<OpeningHours> getHours() { return hours; }
	public void setHours(List<OpeningHours> hours) { this.hours = hours; }

	public String getImageURL() { return imageURL; }
	public void setImageURL(String imageURL) { this.imageURL = imageURL; }

	public String getImageCredit() { return imageCredit; }
	public void setImageCredit(String imageCredit) { this.imageCredit = imageCredit; }

	public String getImageSourceURL() { return imageSourceURL; }
	public void setImageSourceURL(String imageSourceURL) { this.imageSourceURL = imageSourceURL; }

	public double getAverageRating() { return averageRating; }
	public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

	public int getReviewCount() { return reviewCount; }
	public void setReviewCount(int reviewCount) { this.reviewCount = reviewCount; }

	public Timestamp getCreatedTime() { return createdTime; }
	public void setCreatedTime(Timestamp createdTime) { this.createdTime = createdTime; }

	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }
}
