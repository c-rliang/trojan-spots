DROP DATABASE if exists TrojanSpots;

CREATE DATABASE TrojanSpots;
USE TrojanSpots;

DROP TABLE IF EXISTS Users;
DROP TABLE IF EXISTS Locations;
DROP TABLE IF EXISTS Reviews;
DROP TABLE IF EXISTS Requests;
DROP TABLE IF EXISTS Favorites;

CREATE TABLE Users(
	UserID INT AUTO_INCREMENT PRIMARY KEY,
    firstName VARCHAR(50) NOT NULL,
    lastName VARCHAR(50) NOT NULL,
    Username VARCHAR(50) NOT NULL UNIQUE,
    USCEmail VARCHAR(100) NOT NULL UNIQUE CHECK (USCEmail LIKE '%@usc.edu'),
    Password VARCHAR(255) NOT NULL,
    adminStatus BOOLEAN NOT NULL DEFAULT FALSE,
    createdTime DATE NOT NULL DEFAULT (CURRENT_DATE),
    userType ENUM('Student','Professor','Staff','Alumni','Other') NOT NULL DEFAULT 'Other',
    profilePictureURL VARCHAR(500) NULL,
    emailVerified BOOLEAN NOT NULL DEFAULT FALSE,
    verificationToken VARCHAR(128) NULL,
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
    locationType SET('Restaurant','Study Spot','Cafe') NOT NULL,
    imageURL VARCHAR(500) NULL,
    averageRating DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    reviewCount INT UNSIGNED NOT NULL DEFAULT 0,
    createdTime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    description VARCHAR(500) NULL,
    UNIQUE KEY uq_location_name_address (locationName, Address)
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

CREATE INDEX idx_locations_type_rating ON Locations(locationType, averageRating);
CREATE INDEX idx_reviews_location ON Reviews(LocationID);
CREATE INDEX idx_requests_status ON Requests(reviewStatus);