-- Demo locations for the Explore map. Run once, right after TrojanSpots.sql.
--
-- Names, addresses and coordinates are real (from OpenStreetMap).
-- Descriptions, features and opening hours are illustrative: check them before launch.
-- Ratings start at 0 with no reviews; ReviewDAO updates them as reviews come in.

USE TrojanSpots;

-- Ministry of Coffee
INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, features, description)
VALUES ('Ministry of Coffee', '844 W 32nd St', 'Los Angeles', 'CA', '90007', 34.025019, -118.283081,
    'Cafe,Study Spot', 'Wi-Fi,Outdoor Seating',
    'Ministry of Coffee is located near USC Village and offers coffee, tea, pastries, and a welcoming atmosphere.');
SET @id = LAST_INSERT_ID();
INSERT INTO LocationHours (LocationID, dayOfWeek, openTime, closeTime) VALUES
    (@id, 0, '09:00', '17:30'),
    (@id, 1, '07:30', '19:00'),
    (@id, 2, '07:30', '19:00'),
    (@id, 3, '07:30', '19:00'),
    (@id, 4, '07:30', '19:00'),
    (@id, 5, '07:30', '19:00'),
    (@id, 6, '09:00', '17:30');

-- Leavey Library
INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, features, description)
VALUES ('Leavey Library', '651 W 35th St', 'Los Angeles', 'CA', '90089', 34.021785, -118.282940,
    'Study Spot', 'Wi-Fi,Outlets,Outdoor Seating',
    'A late-night study favorite with group study rooms, plenty of outlets, and a courtyard for breaks.');
SET @id = LAST_INSERT_ID();
INSERT INTO LocationHours (LocationID, dayOfWeek, openTime, closeTime) VALUES
    (@id, 0, '00:00', '24:00'),
    (@id, 1, '00:00', '24:00'),
    (@id, 2, '00:00', '24:00'),
    (@id, 3, '00:00', '24:00'),
    (@id, 4, '00:00', '24:00'),
    (@id, 5, '08:00', '22:00'),
    (@id, 6, '08:00', '22:00');

-- Doheny Memorial Library
INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, features, description)
VALUES ('Doheny Memorial Library', '3550 Trousdale Pkwy', 'Los Angeles', 'CA', '90089', 34.020163, -118.283741,
    'Study Spot', 'Wi-Fi,Outlets',
    'USC''s historic main library. The reading rooms are quiet, grand, and great for long focus sessions.');
SET @id = LAST_INSERT_ID();
INSERT INTO LocationHours (LocationID, dayOfWeek, openTime, closeTime) VALUES
    (@id, 0, '10:00', '18:00'),
    (@id, 1, '08:00', '23:00'),
    (@id, 2, '08:00', '23:00'),
    (@id, 3, '08:00', '23:00'),
    (@id, 4, '08:00', '23:00'),
    (@id, 5, '08:00', '18:00'),
    (@id, 6, '10:00', '18:00');

-- Wallis Annenberg Hall (closed on weekends: no rows for days 0 and 6)
INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, features, description)
VALUES ('Wallis Annenberg Hall', '3630 Watt Way', 'Los Angeles', 'CA', '90089', 34.020776, -118.287024,
    'Study Spot', 'Wi-Fi,Outlets',
    'Bright, modern atrium with open seating between classes. Can get busy around noon.');
SET @id = LAST_INSERT_ID();
INSERT INTO LocationHours (LocationID, dayOfWeek, openTime, closeTime) VALUES
    (@id, 1, '07:00', '22:00'),
    (@id, 2, '07:00', '22:00'),
    (@id, 3, '07:00', '22:00'),
    (@id, 4, '07:00', '22:00'),
    (@id, 5, '07:00', '22:00');

-- Seeds Marketplace
INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, features, description)
VALUES ('Seeds Marketplace', '3607 Trousdale Pkwy', 'Los Angeles', 'CA', '90089', 34.020601, -118.286211,
    'Restaurant', 'Wi-Fi,Outdoor Seating',
    'Grab-and-go meals, snacks, and drinks in the Ronald Tutor Campus Center.');
SET @id = LAST_INSERT_ID();
INSERT INTO LocationHours (LocationID, dayOfWeek, openTime, closeTime) VALUES
    (@id, 0, '10:00', '18:00'),
    (@id, 1, '07:30', '21:00'),
    (@id, 2, '07:30', '21:00'),
    (@id, 3, '07:30', '21:00'),
    (@id, 4, '07:30', '21:00'),
    (@id, 5, '07:30', '21:00'),
    (@id, 6, '10:00', '18:00');

-- Parkside Restaurant & Grill
INSERT INTO Locations (locationName, Address, City, State, Zipcode, Latitude, Longitude, locationType, features, description)
VALUES ('Parkside Restaurant & Grill', '3771 McClintock Ave', 'Los Angeles', 'CA', '90089', 34.018882, -118.291089,
    'Restaurant', 'Wi-Fi,Outdoor Seating',
    'Dining hall on the west side of campus with a rotating menu and a quiet patio.');
SET @id = LAST_INSERT_ID();
INSERT INTO LocationHours (LocationID, dayOfWeek, openTime, closeTime) VALUES
    (@id, 0, '09:00', '20:00'),
    (@id, 1, '07:00', '21:00'),
    (@id, 2, '07:00', '21:00'),
    (@id, 3, '07:00', '21:00'),
    (@id, 4, '07:00', '21:00'),
    (@id, 5, '07:00', '21:00'),
    (@id, 6, '09:00', '20:00');

-- Photos: Creative Commons photos, shown straight from where they're hosted (Wikimedia Commons, Flickr),
-- so the page must show each one's credit. No free photo was found for Ministry of Coffee or Parkside,
-- so they keep the icon placeholder. Seeds Marketplace shows the building it's in, the Ronald Tutor Campus Center.
UPDATE Locations SET
    imageURL = 'https://live.staticflickr.com/583/21587309925_503cb7dbeb_b.jpg',
    imageCredit = 'Ken Lund, CC BY-SA 2.0',
    imageSourceURL = 'https://www.flickr.com/photos/75683070@N00/21587309925'
WHERE locationName = 'Leavey Library';

UPDATE Locations SET
    imageURL = 'https://upload.wikimedia.org/wikipedia/commons/thumb/5/5a/Doheny_Memorial_Library_of_USC.jpg/960px-Doheny_Memorial_Library_of_USC.jpg',
    imageCredit = 'EEJCC, CC BY-SA 4.0',
    imageSourceURL = 'https://commons.wikimedia.org/wiki/File:Doheny_Memorial_Library_of_USC.jpg'
WHERE locationName = 'Doheny Memorial Library';

UPDATE Locations SET
    imageURL = 'https://upload.wikimedia.org/wikipedia/commons/thumb/8/87/Wallis_Annenberg_Hall.jpeg/960px-Wallis_Annenberg_Hall.jpeg',
    imageCredit = 'Linzl, CC BY-SA 4.0',
    imageSourceURL = 'https://commons.wikimedia.org/wiki/File:Wallis_Annenberg_Hall.jpeg'
WHERE locationName = 'Wallis Annenberg Hall';

UPDATE Locations SET
    imageURL = 'https://upload.wikimedia.org/wikipedia/commons/thumb/e/e2/Ronald_Tutor_Campus_Center_University_of_Southern_California_2019.jpg/960px-Ronald_Tutor_Campus_Center_University_of_Southern_California_2019.jpg',
    imageCredit = 'Steven Lek, CC BY-SA 4.0',
    imageSourceURL = 'https://commons.wikimedia.org/wiki/File:Ronald_Tutor_Campus_Center_University_of_Southern_California_2019.jpg'
WHERE locationName = 'Seeds Marketplace';
