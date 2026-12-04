-- Test accounts you can log in with while developing (run after TrojanSpots.sql).
-- Both use the password: FightOn2026
--   admin_demo    admin: can open the Admin Dashboard
--   student_demo  a regular student account
-- The accounts in seed_reviews.sql only author sample reviews and can't log in.
USE TrojanSpots;

INSERT INTO Users (firstName, lastName, Username, USCEmail, Password, adminStatus, userType, emailVerified) VALUES
    ('Admin',   'Demo', 'admin_demo',   'demo.admin@usc.edu',   'Jq7rD9KEqyVhaR7FbpoRtg==:PwUNRsokiR0U106unFaqrOgfQSXFN41q2ma1Iex7el8=', TRUE,  'Staff',   TRUE),
    ('Student', 'Demo', 'student_demo', 'demo.student@usc.edu', 'sJYhAveMFLawGXydElz2eQ==:LKpPk8Rk04OMJnDd4XeO9urFbevjs1zUhOY+NuDtI3A=', FALSE, 'Student', TRUE);
