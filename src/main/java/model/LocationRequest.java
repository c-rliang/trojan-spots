package model;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class LocationRequest {
	private int requestID;
	private int userID;
	private String requesterUsername;
	private String locationName;
	private String address;
	private String city;
	private String state;
	private String zipcode;
	private Double latitude; 
	private Double longitude;
	private List<String> locationTypes = new ArrayList<>();
	private String imageURL;
	private String reviewStatus; 
	private Integer reviewedID; 
	private Timestamp createdTime;

	public LocationRequest() {}

	public int getRequestID() { return requestID; }
	public void setRequestID(int requestID) { this.requestID = requestID; }

	public int getUserID() { return userID; }
	public void setUserID(int userID) { this.userID = userID; }

	public String getRequesterUsername() { return requesterUsername; }
	public void setRequesterUsername(String requesterUsername) { this.requesterUsername = requesterUsername; }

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

	public Double getLatitude() { return latitude; }
	public void setLatitude(Double latitude) { this.latitude = latitude; }

	public Double getLongitude() { return longitude; }
	public void setLongitude(Double longitude) { this.longitude = longitude; }

	public List<String> getLocationTypes() { return locationTypes; }
	public void setLocationTypes(List<String> locationTypes) { this.locationTypes = locationTypes; }

	public String getImageURL() { return imageURL; }
	public void setImageURL(String imageURL) { this.imageURL = imageURL; }

	public String getReviewStatus() { return reviewStatus; }
	public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }

	public Integer getReviewedID() { return reviewedID; }
	public void setReviewedID(Integer reviewedID) { this.reviewedID = reviewedID; }

	public Timestamp getCreatedTime() { return createdTime; }
	public void setCreatedTime(Timestamp createdTime) { this.createdTime = createdTime; }
}
