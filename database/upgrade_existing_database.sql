-- For a TrojanSpots database created before email codes and review reporting were added.
-- TrojanSpots.sql already includes all of this; only run this file if you don't want to rebuild
-- (rebuilding = running TrojanSpots.sql and the seed files again). Run it once.
USE TrojanSpots;

-- Email verification codes
ALTER TABLE Users
    ADD COLUMN verificationExpires TIMESTAMP NULL AFTER verificationToken,
    ADD COLUMN verificationAttempts TINYINT UNSIGNED NOT NULL DEFAULT 0 AFTER verificationExpires;

-- Reporting reviews
CREATE TABLE IF NOT EXISTS ReviewReports(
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
