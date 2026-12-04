# Trojan Spots

USC Campus Review Platform: find study spots, cafés and places to eat around campus, read and write
reviews, save favorites, and suggest new places for admins to add.

## Features

| Page | What it does |
|---|---|
| `map.html` | Map of campus spots with search, tag filters, star-rating filter, photos and review previews |
| `login.html` | Log in with your username or USC email |
| `register.html` | Create an account with a USC email |
| `verify.html` | Enter the 6-digit code from the verification email |
| `reviews.html?locationID=3` | Every review of one spot: write, edit, delete, sort, report |
| `profile.html` | Your favorites, reviews and location requests; change username, picture and password |
| `admin.html` | Admins only: approve or deny location requests, edit locations, delete reviews, handle reports |

## Setup

1. **Database (MySQL 8).** Run these in order:
   ```
   database/TrojanSpots.sql          -- creates the database (drops an existing TrojanSpots database!)
   database/seed_locations.sql       -- sample campus spots
   database/seed_reviews.sql         -- sample reviews
   database/seed_test_accounts.sql   -- accounts you can log in with (see the file for the password)
   ```
   Already have the database and don't want to rebuild it? Run `database/upgrade_existing_database.sql`
   to add the columns and table that email codes and review reporting need.
2. **Your MySQL login.** Copy `src/main/java/db.properties.example` to `src/main/java/db.properties`
   and put in your password. `db.properties` is ignored by git.
3. **Run it** in Eclipse on Tomcat 10.1 (Jakarta Servlet 6), Java 17+, then open
   `http://localhost:8080/trojan-spots/`.

## Test accounts

`database/seed_test_accounts.sql` adds `admin_demo` (an admin) and `student_demo`; the password is in
that file. The users in `seed_reviews.sql` only author sample reviews and can't log in.

## Email verification

New accounts must verify their USC email before they can log in. Signing up emails a 6-digit code, and
`verify.html` is where it's entered (logging in to an unverified account goes there too). A code works for
15 minutes and allows 5 wrong tries; "Send me a new code" works once a minute.

Emails are sent through a Gmail account set in `db.properties` (`mail.*` settings; see
`db.properties.example` for the steps, which use a Gmail app password, not the normal password). Without
those settings, or if sending fails, the code is printed to the Eclipse Console instead (look for
`[TrojanSpots]`), so verification can be tested without email.

## API

All responses are JSON; errors are `{"error": "..."}` with a 4xx/5xx status.

| Method | URL | Who |
|---|---|---|
| POST | `api/login` `{identifier, password}` | anyone |
| POST | `api/register` `{firstName, lastName, username, email, password, confirmPassword, userType}` | anyone |
| POST | `api/logout` | anyone |
| GET | `api/me` | anyone |
| POST | `api/verify-email` `{email, code}` · `api/verify-email/resend` `{email}` | anyone |
| GET | `api/locations`, `api/tags` | anyone |
| PUT/DELETE | `api/locations?locationID=…` | admin |
| GET/POST/PUT/DELETE | `api/reviews` (see `docs/REVIEWS.md`) | varies |
| POST | `api/reports` `{reviewID, reason, details?}` | logged in |
| GET · DELETE | `api/reports` · `api/reports?reviewID=…` | admin |
| GET/POST/DELETE | `api/favorites` | logged in |
| GET/PUT | `api/profile`, `api/profile/password` | logged in |
| GET/POST/PUT | `locationRequests` | logged in (approve/deny: admin) |

## Tests

In Eclipse: right-click `src/test/java` → Run As → JUnit Test. The DAO integration tests need the
database; they are skipped if they can't connect.
