# Reviews (Aditi)

Add / edit / delete reviews, average rating, and review sorting.

## Files
| File | What it does |
|---|---|
| `src/main/java/servlet/ReviewServlet.java` | `/api/reviews` JSON endpoint |
| `src/main/java/service/ReviewService.java` | Validation (1–5 stars, 500-character limit), Unicode-aware character count, sorting, average |
| `src/main/java/dao/ReviewDAO.java` | Fixed `add()` (it never ran the INSERT), added `update()`; both refresh `Locations.averageRating` / `reviewCount` |
| `src/main/java/model/Review.java` | Added `belongsToUser()` and `isEdited()` |
| `src/main/webapp/js/reviews.js`, `css/reviews.css` | Reviews section, Write/Edit pop-up, profile "My Reviews" rows |
| `src/main/webapp/reviews.html` | "View All Reviews" page: `reviews.html?locationID=3` |
| `src/test/java/...` | JUnit 5 tests for Testing Plan #5, #6, #7, #9, #10, #11, #18 |

## API
| Method | URL | Body | Who |
|---|---|---|---|
| GET | `api/reviews?locationID=3&sort=newest\|highest\|lowest` | – | anyone |
| GET | `api/reviews?mine=true` | – | logged in |
| POST | `api/reviews` | `{locationID, starRating, reviewText}` | logged in |
| PUT | `api/reviews?reviewID=7` | `{starRating, reviewText}` | author |
| DELETE | `api/reviews?reviewID=7` | – | author or admin |

Errors: `{"error": "..."}` with status 400 / 401 / 403 / 404 / 500.

## For teammates
- **Login (Charlie/Evelyn):** after a successful login, call `util.SessionUser.logIn(request, user)` with the `User` from `UserDAO.login`. It stores `"user"`, `"userID"` and `"adminStatus"` in the session, which is what reviews, favorites, location requests and the admin checks read (all through `SessionUser`). Logging out is already handled by `POST api/logout`.
- **Map panel (Lucas/Evelyn):** after a pin is selected:
  ```html
  <link rel="stylesheet" href="css/reviews.css">
  <script src="js/reviews.js"></script>
  ```
  ```js
  TrojanReviews.mount(document.getElementById("reviews"), locationID, {
      limit: 3, showViewAll: true,
      onChange: s => { /* update the panel's s.averageRating and s.reviewCount */ }
  });
  ```
- **Profile (Evelyn/Lucas):** `TrojanReviews.mountMyReviews(document.getElementById("my-reviews"));`
- **Admin (Amy/Natalie):** `DELETE api/reviews?reviewID=…` works for admins, and so does `ReviewDAO.delete(id, adminID, true)`. Reporting a review (Testing Plan #8) is part of the admin system.

## Running the tests
In Eclipse: right-click `src/test/java` → Run As → JUnit Test. The `ReviewDAOIntegrationTest` tests need the
`TrojanSpots` database (run `database/TrojanSpots.sql`) and your password in `util/DatabaseConnection`. If
they can't connect, they are skipped instead of failing.
