-- Demo users, reviews and favorites, for showing the Reviews section, review sorting and the
-- star-rating filter. Run once, after TrojanSpots.sql and seed_locations.sql.
--
-- Everything here is made up for demonstration: the people, their USC emails and their reviews.
-- The demo accounts can't log in (their Password is not a real hash). Don't load this into a
-- real deployment.
--
-- Average ratings this produces (for trying the Rating filter):
--   Doheny 4.6, Leavey 4.3, Ministry of Coffee 4.3, Wallis Annenberg 3.6, Seeds 3.2, Parkside 2.5
--   so 4 stars & up shows 3 spots, 3 & up shows 5, 2 & up shows all 6, and 5 stars shows none.

USE TrojanSpots;

INSERT INTO Users (firstName, lastName, Username, USCEmail, Password, userType, emailVerified) VALUES
    ('Tommy', 'Trojan',   'tommy_trojan',    'demo.tommy.trojan@usc.edu',   'demo-account-cannot-log-in', 'Student',   TRUE),
    ('Maya',  'Chen',     'leavey_nightowl', 'demo.maya.chen@usc.edu',      'demo-account-cannot-log-in', 'Student',   TRUE),
    ('Diego', 'Ramirez',  'fighton_grad',    'demo.diego.ramirez@usc.edu',  'demo-account-cannot-log-in', 'Student',   TRUE),
    ('Priya', 'Nair',     'coffee_and_code', 'demo.priya.nair@usc.edu',     'demo-account-cannot-log-in', 'Student',   TRUE),
    ('Sam',   'Okafor',   'archlover_usc',   'demo.sam.okafor@usc.edu',     'demo-account-cannot-log-in', 'Alumni',    TRUE),
    ('Dana',  'Hughes',   'prof_hughes',     'demo.dana.hughes@usc.edu',    'demo-account-cannot-log-in', 'Professor', TRUE),
    ('Tess',  'Morgan',   'trojan_tess',     'demo.tess.morgan@usc.edu',    'demo-account-cannot-log-in', 'Student',   TRUE),
    ('Kai',   'Nakamura', 'village_runner',  'demo.kai.nakamura@usc.edu',   'demo-account-cannot-log-in', 'Staff',     TRUE),
    ('Ben',   'Alvarez',  'bookstack_ben',   'demo.ben.alvarez@usc.edu',    'demo-account-cannot-log-in', 'Student',   TRUE);

SET @tommy = (SELECT UserID FROM Users WHERE Username = 'tommy_trojan');
SET @maya  = (SELECT UserID FROM Users WHERE Username = 'leavey_nightowl');
SET @diego = (SELECT UserID FROM Users WHERE Username = 'fighton_grad');
SET @priya = (SELECT UserID FROM Users WHERE Username = 'coffee_and_code');
SET @sam   = (SELECT UserID FROM Users WHERE Username = 'archlover_usc');
SET @dana  = (SELECT UserID FROM Users WHERE Username = 'prof_hughes');
SET @tess  = (SELECT UserID FROM Users WHERE Username = 'trojan_tess');
SET @kai   = (SELECT UserID FROM Users WHERE Username = 'village_runner');
SET @ben   = (SELECT UserID FROM Users WHERE Username = 'bookstack_ben');

SET @coffee   = (SELECT LocationID FROM Locations WHERE locationName = 'Ministry of Coffee');
SET @leavey   = (SELECT LocationID FROM Locations WHERE locationName = 'Leavey Library');
SET @doheny   = (SELECT LocationID FROM Locations WHERE locationName = 'Doheny Memorial Library');
SET @wallis   = (SELECT LocationID FROM Locations WHERE locationName = 'Wallis Annenberg Hall');
SET @seeds    = (SELECT LocationID FROM Locations WHERE locationName = 'Seeds Marketplace');
SET @parkside = (SELECT LocationID FROM Locations WHERE locationName = 'Parkside Restaurant & Grill');

INSERT INTO Reviews (UserID, LocationID, starRating, reviewText, postedTime) VALUES
    -- Ministry of Coffee: 5, 5, 4, 4, 3, 5
    (@tommy, @coffee, 5, 'My go-to before 9 am lectures. The iced latte is consistently good and the line moves fast even when it looks long.', NOW() - INTERVAL 2 DAY),
    (@priya, @coffee, 5, 'Great spot to sit outside with a laptop for an hour. The Wi-Fi held up fine for a video call.', NOW() - INTERVAL 9 DAY),
    (@tess,  @coffee, 4, 'Pastries are fresh and the staff is friendly. Tables fill up quickly in the afternoon, so go early if you want one.', NOW() - INTERVAL 17 DAY),
    (@diego, @coffee, 4, 'Solid coffee. A little pricey for a daily habit, but the cold brew got me through midterms.', NOW() - INTERVAL 31 DAY),
    (@kai,   @coffee, 3, 'Good coffee, but there are only a few outlets, so it is not the place for a long study session.', NOW() - INTERVAL 46 DAY),
    (@ben,   @coffee, 5, 'Friendly baristas and a relaxed vibe. Perfect for meeting a study group before heading to the library.', NOW() - INTERVAL 63 DAY),

    -- Leavey Library: 5, 4, 5, 4, 5, 3
    (@maya,  @leavey, 5, 'Open late and the group study rooms are a lifesaver during project weeks. Book a room a day or two ahead during finals.', NOW() - INTERVAL 5 HOUR),
    (@tommy, @leavey, 4, 'Plenty of outlets and reliable Wi-Fi. The main floor gets loud in the evening, so head downstairs if you need quiet.', NOW() - INTERVAL 6 DAY),
    (@ben,   @leavey, 5, 'Best place on campus to grind through a problem set. The courtyard is nice for a quick break.', NOW() - INTERVAL 12 DAY),
    (@priya, @leavey, 4, 'Great for long sessions, but finding a seat during finals week is tough.', NOW() - INTERVAL 24 DAY),
    (@diego, @leavey, 5, 'The late-night hours make this my default study spot. Clean, bright, and everything you need.', NOW() - INTERVAL 40 DAY),
    (@tess,  @leavey, 3, 'Useful, but it is packed and warm in the afternoons. Come early or late.', NOW() - INTERVAL 75 DAY),

    -- Doheny Memorial Library: 5, 5, 5, 4, 4
    (@sam,   @doheny, 5, 'The reading room is one of the most beautiful spaces on campus. Perfect for quiet, focused work.', NOW() - INTERVAL 1 DAY),
    (@dana,  @doheny, 5, 'Quiet, grand and great for deep work. I recommend it to my students before exams.', NOW() - INTERVAL 15 DAY),
    (@ben,   @doheny, 5, 'If you need total silence, this is it. Outlets at the long tables can be hard to find, so charge up first.', NOW() - INTERVAL 22 DAY),
    (@tess,  @doheny, 4, 'Gorgeous building, but the Wi-Fi gets spotty in a few corners.', NOW() - INTERVAL 38 DAY),
    (@maya,  @doheny, 4, 'I love studying here in the morning. It closes earlier than Leavey, so I switch over at night.', NOW() - INTERVAL 57 DAY),

    -- Wallis Annenberg Hall: 4, 4, 3, 4, 3
    (@diego, @wallis, 4, 'Bright atrium with lots of seating between classes. The natural light makes it a nice place to work.', NOW() - INTERVAL 3 DAY),
    (@priya, @wallis, 4, 'Good outlets along the walls and fast Wi-Fi.', NOW() - INTERVAL 11 DAY),
    (@tess,  @wallis, 3, 'Really busy around noon, and the echo makes it hard to focus.', NOW() - INTERVAL 27 DAY),
    (@dana,  @wallis, 4, 'A pleasant place to meet students between classes.', NOW() - INTERVAL 44 DAY),
    (@kai,   @wallis, 3, 'Closed on weekends, which makes it less useful when you want to study on a Saturday.', NOW() - INTERVAL 80 DAY),

    -- Seeds Marketplace: 4, 3, 2, 4, 3
    (@kai,   @seeds, 4, 'Quick grab-and-go option between meetings. The salads and wraps are decent.', NOW() - INTERVAL 4 DAY),
    (@tess,  @seeds, 3, 'Convenient spot in the campus center, but the choices run low late in the day.', NOW() - INTERVAL 13 DAY),
    (@maya,  @seeds, 2, 'Lines get long at lunch and the prices are high for the portion sizes.', NOW() - INTERVAL 29 DAY),
    (@ben,   @seeds, 4, 'Good place to grab snacks and drinks before heading to the library.', NOW() - INTERVAL 52 DAY),
    (@diego, @seeds, 3, 'Fine for a quick bite. The outdoor seating nearby is nice when the weather is good.', NOW() - INTERVAL 90 DAY),

    -- Parkside Restaurant & Grill: 2, 3, 4, 2, 3, 1
    (@tommy, @parkside, 2, 'The menu rotates, but my food was lukewarm both times I went. The patio is pleasant, though.', NOW() - INTERVAL 8 DAY),
    (@dana,  @parkside, 3, 'The patio is a quiet place to eat. Food quality is hit or miss.', NOW() - INTERVAL 19 DAY),
    (@sam,   @parkside, 4, 'Good variety, and the menu changes often enough that it never gets boring.', NOW() - INTERVAL 33 DAY),
    (@maya,  @parkside, 2, 'Far from my classes and the hours are limited. Not worth the walk for me.', NOW() - INTERVAL 48 DAY),
    (@priya, @parkside, 3, 'Calm place to eat and catch up on readings, but the food is just okay.', NOW() - INTERVAL 66 DAY),
    (@kai,   @parkside, 1, 'Waited twenty minutes for a grill order that came out cold.', NOW() - INTERVAL 101 DAY);

-- Posted in the past and never edited: without this, updatedTime would be now and every review would show as edited
UPDATE Reviews SET updatedTime = postedTime
WHERE ReviewID > 0 AND UserID IN (@tommy, @maya, @diego, @priya, @sam, @dana, @tess, @kai, @ben);

-- Tommy's saved spots (the demo profile)
INSERT INTO Favorites (UserID, LocationID, createdTime) VALUES
    (@tommy, @coffee, NOW() - INTERVAL 1 DAY),
    (@tommy, @leavey, NOW() - INTERVAL 10 DAY),
    (@tommy, @doheny, NOW() - INTERVAL 20 DAY);

-- Same averages ReviewDAO keeps up to date when reviews are added, edited or deleted
-- (the LocationID > 0 condition is only there so MySQL Workbench's safe-update mode allows it)
UPDATE Locations l SET
    averageRating = COALESCE((SELECT ROUND(AVG(r.starRating), 2) FROM Reviews r WHERE r.LocationID = l.LocationID), 0),
    reviewCount = (SELECT COUNT(*) FROM Reviews r WHERE r.LocationID = l.LocationID)
WHERE l.LocationID > 0;
