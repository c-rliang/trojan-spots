DROP DATABASE if exists TrojanSpots;

CREATE DATABASE TrojanSpots;
USE TrojanSpots;

DROP TABLE IF EXISTS Users;
DROP TABLE IF EXISTS Locations;
DROP TABLE IF EXISTS LocationHours;
DROP TABLE IF EXISTS Reviews;
DROP TABLE IF EXISTS Requests;
DROP TABLE IF EXISTS Favorites;
DROP TABLE IF EXISTS ReviewReports;

CREATE TABLE Users(
	UserID INT AUTO_INCREMENT PRIMARY KEY,
    firstName VARCHAR(50) NOT NULL,
    lastName VARCHAR(50) NOT NULL,
    Username VARCHAR(50) NOT NULL UNIQUE,
    USCEmail VARCHAR(100) NOT NULL UNIQUE CHECK (USCEmail LIKE '%@usc.edu'),
    Password VARCHAR(255) NOT NULL,
    adminStatus BOOLEAN NOT NULL DEFAULT FALSE,
    createdTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    userType ENUM('Student','Professor','Staff','Alumni','Other') NOT NULL DEFAULT 'Other',
    profilePictureURL VARCHAR(500) NULL,
    emailVerified BOOLEAN NOT NULL DEFAULT FALSE,
    -- Email verification: the hashed 6-digit code, when it stops working, and wrong guesses so far
    verificationToken VARCHAR(128) NULL,
    verificationExpires TIMESTAMP NULL,
    verificationAttempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
    INDEX idx_users_token (verificationToken)
);

CREATE TABLE Locations(
    LocationID INT AUTO_INCREMENT PRIMARY KEY,
    locationName VARCHAR(100) NOT NULL,
    Address VARCHAR(100) NOT NULL,
    City VARCHAR(50) NOT NULL DEFAULT 'Los Angeles',
    State CHAR(2) NOT NULL DEFAULT 'CA',
    Zipcode VARCHAR(10) NOT NULL,
    Latitude DECIMAL(9,6) NOT NULL,
    Longitude DECIMAL(9,6) NOT NULL,
    -- The allowed values of these two columns are the standard tags in model/LocationTag.java: keep them in sync
    locationType SET('Restaurant','Study Spot','Cafe') NOT NULL,
    features SET('Wi-Fi','Outlets','Outdoor Seating') NOT NULL DEFAULT '',
    imageURL VARCHAR(500) NULL,
    -- Who to credit for the photo and the page it came from, e.g. 'Ken Lund, CC BY-SA 2.0' and its Flickr page.
    -- Creative Commons photos must show this credit wherever they appear.
    imageCredit VARCHAR(255) NULL,
    imageSourceURL VARCHAR(500) NULL,
    averageRating DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    reviewCount INT UNSIGNED NOT NULL DEFAULT 0,
    createdTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    description VARCHAR(500) NULL,
    UNIQUE KEY uq_location_name_address (locationName, Address)
);

-- Opening hours: one row per day a location is open. A day with no row means closed.
-- dayOfWeek: 0 = Sunday ... 6 = Saturday (same numbering as JavaScript's Date.getDay()).
-- Open 24 hours = '00:00:00' to '24:00:00'. Closing after midnight goes past 24:00, e.g. '26:00:00' = 2 am.
CREATE TABLE LocationHours(
    LocationID INT NOT NULL,
    dayOfWeek TINYINT NOT NULL CHECK (dayOfWeek BETWEEN 0 AND 6),
    openTime TIME NOT NULL,
    closeTime TIME NOT NULL,
    PRIMARY KEY (LocationID, dayOfWeek),
    CHECK (openTime >= '00:00:00' AND openTime < closeTime AND closeTime <= '48:00:00'),
    FOREIGN KEY (LocationID) REFERENCES Locations(LocationID) ON DELETE CASCADE
);

CREATE TABLE Reviews(
    ReviewID INT AUTO_INCREMENT PRIMARY KEY,
    UserID INT NOT NULL,
    LocationID INT NOT NULL,
    starRating TINYINT NOT NULL CHECK (starRating BETWEEN 0 AND 5),
    reviewText TEXT NULL,
	postedTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updatedTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (UserID) REFERENCES Users(UserID) ON DELETE CASCADE,
    FOREIGN KEY (LocationID) REFERENCES Locations(LocationID) ON DELETE CASCADE
);

CREATE TABLE Requests(
    RequestID INT AUTO_INCREMENT PRIMARY KEY,
	UserID INT NOT NULL, 
    locationName VARCHAR(100) NOT NULL,
    Address VARCHAR(100) NOT NULL,
    City VARCHAR(50) NOT NULL DEFAULT 'Los Angeles',
    State CHAR(2) NOT NULL DEFAULT 'CA',
    Zipcode VARCHAR(10) NOT NULL,
    Latitude DECIMAL(9,6) NULL,
    Longitude DECIMAL(9,6) NULL,
    locationType SET('Restaurant','Study Spot','Cafe') NOT NULL,
	imageURL VARCHAR(500) NOT NULL,
	reviewStatus ENUM('Pending','Approved','Rejected') NOT NULL DEFAULT 'Pending',
    ReviewedID INT NULL,
    createdTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (UserID) REFERENCES Users(UserID) ON DELETE CASCADE,
    FOREIGN KEY (ReviewedID) REFERENCES Users(UserID) ON DELETE SET NULL
);

CREATE TABLE Favorites(
    UserID INT NOT NULL,
    LocationID INT NOT NULL,
    createdTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (UserID, LocationID),
    FOREIGN KEY (UserID) REFERENCES Users(UserID) ON DELETE CASCADE,
    FOREIGN KEY (LocationID) REFERENCES Locations(LocationID) ON DELETE CASCADE
);

-- A user flagging someone else's review for the admins. One report per user per review.
-- Admins see open reports on the dashboard's Reviews tab; dismissing a review's reports deletes them,
-- and deleting the review deletes them too.
CREATE TABLE ReviewReports(
    ReportID INT AUTO_INCREMENT PRIMARY KEY,
    ReviewID INT NOT NULL,
    UserID INT NOT NULL,
    reason ENUM('Spam','Offensive','Off-topic','Inaccurate','Other') NOT NULL,
    details VARCHAR(300) NULL,
    createdTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_report_review_user (ReviewID, UserID),
    FOREIGN KEY (ReviewID) REFERENCES Reviews(ReviewID) ON DELETE CASCADE,
    FOREIGN KEY (UserID) REFERENCES Users(UserID) ON DELETE CASCADE
);

CREATE INDEX idx_locations_type_rating ON Locations(locationType, averageRating);
CREATE INDEX idx_reviews_location ON Reviews(LocationID);
CREATE INDEX idx_requests_status ON Requests(reviewStatus);