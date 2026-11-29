package model;

import java.time.LocalDate;

public class User {
	private int userID;
    private String firstName;
    private String lastName;
    private String username;
	private String uscEmail;
	private String password;
    private boolean adminStatus;
	private LocalDate createdTime;
    private String userType; 
    private String profilePictureURL;
    private boolean emailVerified;
    private String verificationToken; 


	public User() {}

	public User(int userID, String firstName, String lastName, String username, 
    String uscEmail, String password, boolean adminStatus, LocalDate createdTime,
    String userType, String profilePictureURL, boolean emailVerified, String verificationToken) {
		this.userID = userID;
        this.firstName = firstName;
        this.lastName = lastName;
		this.username = username;
		this.uscEmail = uscEmail;
		this.password = password;
        this.adminStatus = adminStatus;
        this.createdTime = createdTime;
        this.userType = userType;
        this.profilePictureURL = profilePictureURL;
        this.emailVerified = emailVerified;
        this.verificationToken = verificationToken; 
	}

	public int getId() {return userID;}
	public void setId(int id) {this.userID = id;}

    public String getFirstName(){return firstName;}
    public void setFirstName(String fname) {this.firstName = fname;}

    public String getLastName(){return lastName;}
    public void setLastName(String lname) {this.lastName = lname;}

	public String getUsername() {return username;}
	public void setUsername(String username) {this.username = username;}

	public String getEmail() {return uscEmail;}
	public void setEmail(String email) {this.uscEmail = email;}

	public String getPassword() {return password;}
	public void setPassword(String password) {this.password = password;}

    public boolean getAdminStatus() {return adminStatus;}
	public void setAdminStatus(boolean status) {this.adminStatus = status;}

    public LocalDate getCreatedTime() {return createdTime;}
	public void setCreatedTime(LocalDate time) {this.createdTime = time;}

    public String getUserType() {return userType;}
	public void setUserType(String type) {this.userType = type;}

    public String getProfilePicURL() {return profilePictureURL;}
	public void setProfilePicURL(String url) {this.profilePictureURL = url;}

    public boolean getEmailVerification() {return emailVerified;}
	public void setEmailVerification(boolean eVerified) {this.emailVerified = eVerified;}

    public String getVerificationToken() {return verificationToken;}
	public void setVerificationToken(String token) {this.verificationToken = token;}
	
}