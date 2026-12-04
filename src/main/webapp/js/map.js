/**
 * Explore page: a Leaflet map of USC with one pin per location. Selecting a pin
 * (or a Recommended Spots card) shows that location's details in the sidebar.
 *
 * Locations come from GET api/locations (servlet.LocationServlet) and the standard
 * tags used for filters and chips from GET api/tags (servlet.TagServlet). The review
 * preview uses GET api/reviews (servlet.ReviewServlet).
 *
 * Logged in (GET api/me, servlet.CurrentUserServlet): the header shows the user and links
 * to their profile, and the bookmark buttons save spots with api/favorites
 * (servlet.FavoriteServlet). Saved spots get a gold-ringed bookmark pin on the map.
 * Logged out: the header and the bookmark buttons lead to the login page.
 */
(function () {
	"use strict";

	var USC_CENTER = [34.0224, -118.2851];
	var DEFAULT_ZOOM = 16;
	var REVIEW_PREVIEW_LIMIT = 3;
	var SEARCH_DELAY = 300; // ms to wait after the last keystroke before searching
	var TOAST_TIME = 4000; // ms a message stays at the bottom of the page
	var LOGIN_PAGE = "login.html";
	var PROFILE_PAGE = "profile.html";

	// Icons for the standard tags (keyed by stored value). A tag added later without an icon gets i-tag.
	var TAG_ICONS = {
		"Cafe": "i-cup", "Study Spot": "i-laptop", "Restaurant": "i-utensils",
		"Wi-Fi": "i-wifi", "Outlets": "i-plug", "Outdoor Seating": "i-sun"
	};
	// Which type's icon a photo placeholder shows when a spot has several types
	var PHOTO_ICON_PRIORITY = ["Cafe", "Restaurant", "Study Spot"];

	var map;
	var markerLayer;
	var tagCategories = []; // from api/tags: [{key, label, match, tags: [{value, label}]}]
	var locationsById = new Map(); // the locations currently on the map
	var markersById = new Map();
	var cardsById = new Map();
	var currentUser = null; // from api/me; null when logged out
	var savedIds = new Set(); // the logged-in user's favorite location IDs
	var savingIds = new Set(); // favorites with a save/remove request still on its way
	var savedLegend = null; // map key for the saved-spot pin
	var selectedId = null;
	var filterRequest = 0; // lets a slow, older filter request be ignored
	var searchTimer = null;
	var toastTimer = null;

	var exploreView = document.getElementById("explore-view");
	var detailView = document.getElementById("detail-view");
	var sidebar = document.getElementById("sidebar");
	var recommended = document.getElementById("recommended");
	var filtersForm = document.getElementById("filters");
	var searchInput = filtersForm.querySelector('input[name="q"]');
	var tagFilters = document.getElementById("tag-filters");
	var filterStatus = document.getElementById("filter-status");
	var applyButton = filtersForm.querySelector(".apply-button");
	var userChip = document.getElementById("user-chip");
	var userMenuButton = document.getElementById("user-menu-button");
	var adminLink = document.getElementById("admin-link");
	var toast = document.getElementById("toast");

	// The arrow next to the user's name: My Profile / Log Out (js/userMenu.js)
	var userMenu = TrojanUserMenu.attach(userMenuButton, document.getElementById("user-menu"), {
		onLoggedOut: function () {
			setCurrentUser(null);
			showToast("You're logged out.");
		}
	});

	// ---------- data ----------

	// Resolves with the parsed JSON body. Rejects with an Error carrying the server's {"error"}
	// message (or the HTTP status) and the status code as error.status.
	function requestJson(url, options) {
		options = options || {};
		var headers = { "Accept": "application/json" };
		if (options.json !== undefined) {
			headers["Content-Type"] = "application/json";
		}
		return fetch(url, {
			method: options.method || "GET",
			headers: headers,
			body: options.json !== undefined ? JSON.stringify(options.json) : undefined
		}).then(function (res) {
			return res.json().catch(function () { return {}; }).then(function (body) {
				if (!res.ok) {
					var error = new Error(body.error || "Request failed (" + res.status + ")");
					error.status = res.status;
					throw error;
				}
				return body;
			});
		});
	}

	function getJson(url) {
		return requestJson(url);
	}

	function loadTags() {
		return getJson("api/tags").then(function (body) { return body.categories || []; });
	}

	// params: URLSearchParams of filters (q, type, feature, minRating), or nothing for every location
	function loadLocations(params) {
		var query = params ? params.toString() : "";
		return getJson("api/locations" + (query ? "?" + query : "")).then(function (body) { return body.locations || []; });
	}

	function loadReviewPreview(loc) {
		if (!loc.reviewCount) {
			return Promise.resolve([]);
		}
		return getJson("api/reviews?locationID=" + encodeURIComponent(loc.locationID) + "&sort=newest")
			.then(function (body) { return (body.reviews || []).slice(0, REVIEW_PREVIEW_LIMIT); });
	}

	// Resolves with the logged-in user, or null when logged out
	function loadCurrentUser() {
		return getJson("api/me").then(function (body) { return body.loggedIn ? body.user : null; });
	}

	// Resolves with the IDs of the logged-in user's favorite spots
	function loadFavoriteIds() {
		return getJson("api/favorites").then(function (body) {
			return (body.favorites || []).map(function (loc) { return loc.locationID; });
		});
	}

	function sendFavorite(id, save) {
		return save
			? requestJson("api/favorites", { method: "POST", json: { locationID: id } })
			: requestJson("api/favorites?locationID=" + encodeURIComponent(id), { method: "DELETE" });
	}

	// ---------- small helpers ----------

	function escapeHtml(value) {
		return String(value == null ? "" : value)
			.replace(/&/g, "&amp;")
			.replace(/</g, "&lt;")
			.replace(/>/g, "&gt;")
			.replace(/"/g, "&quot;")
			.replace(/'/g, "&#39;");
	}

	function icon(name, extraClass) {
		return '<svg class="icon ' + (extraClass || "") + '" aria-hidden="true"><use href="#' + name + '"></use></svg>';
	}

	function formatRating(value) {
		return Number(value || 0).toFixed(1);
	}

	function reviewCountText(count) {
		return "(" + count + (count === 1 ? " review)" : " reviews)");
	}

	var relativeTime = new Intl.RelativeTimeFormat("en", { numeric: "auto" });

	// Accepts milliseconds (what the servlets send) or an ISO date string
	function timeAgo(time) {
		var seconds = (new Date(time) - Date.now()) / 1000;
		var units = [["year", 31536000], ["month", 2592000], ["week", 604800], ["day", 86400], ["hour", 3600], ["minute", 60]];
		for (var i = 0; i < units.length; i++) {
			if (Math.abs(seconds) >= units[i][1]) {
				return relativeTime.format(Math.round(seconds / units[i][1]), units[i][0]);
			}
		}
		return "just now";
	}

	// A location's tags as display labels, in the standard order (types first, then features).
	// Anything not in the standard list is still shown, as stored.
	function tagsFor(loc) {
		var remaining = (loc.locationTypes || []).concat(loc.features || []);
		var labels = [];
		tagCategories.forEach(function (category) {
			category.tags.forEach(function (tag) {
				var index = remaining.indexOf(tag.value);
				if (index !== -1) {
					labels.push(tag.label);
					remaining.splice(index, 1);
				}
			});
		});
		return labels.concat(remaining);
	}

	function chipsHtml(loc) {
		return '<ul class="chips">' + tagsFor(loc).map(function (tag) {
			return '<li class="chip">' + escapeHtml(tag) + "</li>";
		}).join("") + "</ul>";
	}

	function ratingHtml(loc) {
		if (!loc.reviewCount) {
			return '<p class="rating"><span class="rating-count">No reviews yet</span></p>';
		}
		return '<p class="rating">'
			+ '<span class="rating-value">' + formatRating(loc.averageRating) + "</span>"
			+ icon("i-star", "icon-star")
			+ '<span class="visually-hidden">out of 5 stars</span>'
			+ '<span class="rating-count">' + reviewCountText(loc.reviewCount) + "</span>"
			+ "</p>";
	}

	function isWebUrl(url) {
		return /^https?:\/\//i.test(url || "");
	}

	// A photo can be on another site (https://...) or in this project, e.g. assets/locations/leavey.jpg
	function isImageUrl(url) {
		return isWebUrl(url) || (!!url && !/^[a-z][a-z0-9+.-]*:/i.test(url));
	}

	function externalLink(url, label) {
		return '<a href="' + escapeHtml(url) + '" target="_blank" rel="noopener noreferrer">' + escapeHtml(label) + "</a>";
	}

	// The icon a spot without a photo shows. MySQL returns SET values in column order,
	// so pick the type by priority instead of position.
	function placeholderIcon(loc) {
		var types = loc.locationTypes || [];
		var iconType = PHOTO_ICON_PRIORITY.filter(function (t) { return types.indexOf(t) !== -1; })[0];
		return TAG_ICONS[iconType] || "i-pin";
	}

	function placeholderHtml(iconName) {
		return '<div class="photo photo-placeholder">' + icon(iconName) + "</div>";
	}

	// e.g. "CC BY-SA 4.0" -> by-sa, 4.0
	var LICENSE_PATTERN = /\bCC (BY(?:-(?:SA|NC|ND))*) (\d\.\d)\b/;

	// imageCredit "Ken Lund, CC BY-SA 2.0" -> "Photo: Ken Lund, CC BY-SA 2.0", with the name
	// linking to where the photo came from and the license to its summary on creativecommons.org
	function creditHtml(loc) {
		var credit = loc.imageCredit;
		if (!credit) {
			return "";
		}
		var license = LICENSE_PATTERN.exec(credit);
		var who = license ? credit.slice(0, license.index).replace(/[\s,]+$/, "") : credit;
		var html = isWebUrl(loc.imageSourceURL) ? externalLink(loc.imageSourceURL, who || "Source") : escapeHtml(who);
		if (license) {
			var licenseUrl = "https://creativecommons.org/licenses/" + license[1].toLowerCase() + "/" + license[2] + "/";
			html += (html ? ", " : "") + externalLink(licenseUrl, license[0])
				+ escapeHtml(credit.slice(license.index + license[0].length));
		}
		return '<figcaption class="photo-credit">Photo: ' + html + "</figcaption>";
	}

	// The name sits right next to the photo, so the image itself needs no alt text
	function photoHtml(loc) {
		if (!isImageUrl(loc.imageURL)) {
			return placeholderHtml(placeholderIcon(loc));
		}
		return '<figure class="photo" data-fallback-icon="' + placeholderIcon(loc) + '">'
			+ '<img src="' + escapeHtml(loc.imageURL) + '" alt="" decoding="async">'
			+ creditHtml(loc)
			+ "</figure>";
	}

	// Logged out, the button leads to the login page instead of saving
	function bookmarkHtml(loc) {
		var saved = savedIds.has(loc.locationID);
		return '<button type="button" class="bookmark-button" data-bookmark="' + loc.locationID + '"'
			+ ' aria-pressed="' + saved + '" aria-label="Save ' + escapeHtml(loc.locationName) + '"'
			+ ' title="' + (currentUser ? (saved ? "Saved" : "Save") : "Log in to save spots") + '">'
			+ icon("i-bookmark") + "</button>";
	}

	// ---------- map ----------

	// Every pin has both a dot and a bookmark; CSS shows the bookmark on saved spots (.is-saved)
	var PIN_SVG = '<span class="pin"><svg viewBox="0 0 30 40" aria-hidden="true">'
		+ '<path class="pin-body" d="M15 1C7.3 1 1 7.1 1 14.7 1 24.6 15 39 15 39s14-14.4 14-24.3C29 7.1 22.7 1 15 1z"/>'
		+ '<circle class="pin-dot" cx="15" cy="14.5" r="5"/>'
		+ '<path class="pin-bookmark" d="M10.5 8.5h9v12l-4.5-3-4.5 3z"/></svg></span>';

	function initMap() {
		map = L.map("map", { center: USC_CENTER, zoom: DEFAULT_ZOOM });
		L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
			maxZoom: 19,
			attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
		}).addTo(map);
		markerLayer = L.layerGroup().addTo(map);

		// A small key in the corner explaining the saved-spot pin; shown only when one is on the map
		savedLegend = L.control({ position: "bottomleft" });
		savedLegend.onAdd = function () {
			var el = L.DomUtil.create("div", "map-legend");
			el.innerHTML = '<span class="pin-marker is-saved" aria-hidden="true">' + PIN_SVG + "</span>Your saved spots";
			return el;
		};
	}

	var legendShown = false;

	function updateLegend() {
		var anySavedPin = Array.from(markersById.keys()).some(function (id) { return savedIds.has(id); });
		if (anySavedPin !== legendShown) {
			if (anySavedPin) {
				savedLegend.addTo(map);
			} else {
				savedLegend.remove();
			}
			legendShown = anySavedPin;
		}
	}

	// Saved spots get the bookmark pin, sit above the other pins and say "saved" to screen readers
	function updateMarker(id) {
		var marker = markersById.get(id);
		var loc = locationsById.get(id);
		if (!marker || !loc) {
			return;
		}
		var saved = savedIds.has(id);
		var el = marker.getElement();
		el.classList.toggle("is-saved", saved);
		el.setAttribute("aria-label", loc.locationName + (saved ? ", saved" : ""));
		marker.setZIndexOffset(id === selectedId ? 1000 : saved ? 500 : 0);
	}

	function addMarker(loc) {
		var marker = L.marker([loc.latitude, loc.longitude], {
			icon: L.divIcon({
				className: "pin-marker",
				html: PIN_SVG,
				iconSize: [30, 40],
				iconAnchor: [15, 40],
				tooltipAnchor: [0, -38]
			}),
			title: loc.locationName,
			riseOnHover: true
		}).addTo(markerLayer);

		marker.bindTooltip(escapeHtml(loc.locationName), { direction: "top", className: "pin-tooltip" });
		marker.on("click", function () { selectLocation(loc.locationID); });

		// Leaflet makes markers focusable; give them a name and button keys (Leaflet's own
		// Enter handling relies on the old "keypress" event, which isn't always fired)
		var el = marker.getElement();
		el.setAttribute("role", "button");
		el.addEventListener("keydown", function (event) {
			if (event.key === "Enter" || event.key === " ") {
				event.preventDefault();
				selectLocation(loc.locationID);
			}
		});

		markersById.set(loc.locationID, marker);
		updateMarker(loc.locationID); // sets the aria-label too
	}

	function fitToMarkers() {
		if (markersById.size === 0) {
			return;
		}
		var bounds = L.latLngBounds(Array.from(markersById.values()).map(function (m) { return m.getLatLng(); }));
		map.fitBounds(bounds, { padding: [48, 48], maxZoom: 17 });
	}

	// ---------- recommended cards ----------

	function renderCards(locations) {
		var sorted = locations.slice().sort(function (a, b) { return b.averageRating - a.averageRating; });
		recommended.innerHTML = sorted.map(function (loc) {
			return '<article class="spot-card" data-id="' + loc.locationID + '">'
				+ photoHtml(loc)
				+ bookmarkHtml(loc)
				+ '<div class="card-body">'
				+ '<h3 class="card-title"><button type="button" class="card-link" data-select="' + loc.locationID + '">'
				+ icon("i-pin") + "<span>" + escapeHtml(loc.locationName) + "</span></button></h3>"
				+ ratingHtml(loc)
				+ chipsHtml(loc)
				+ "</div></article>";
		}).join("");

		recommended.querySelectorAll(".spot-card").forEach(function (card) {
			cardsById.set(Number(card.dataset.id), card);
		});
	}

	// ---------- detail view ----------

	var DAY_NAMES = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];
	var DAY_SHORT = ["Sun.", "Mon.", "Tue.", "Wed.", "Thu.", "Fri.", "Sat."];

	// "17:30" -> "5:30 pm"; hours past 24 (closing after midnight) wrap around
	function formatClock(hhmm) {
		var parts = String(hhmm).split(":");
		var hour = Number(parts[0]) % 24;
		var suffix = hour < 12 ? "am" : "pm";
		return (hour % 12 === 0 ? 12 : hour % 12) + ":" + (parts[1] || "00") + " " + suffix;
	}

	function formatSpan(h) {
		if (!h) {
			return "Closed";
		}
		if (h.openTime === "00:00" && h.closeTime === "24:00") {
			return "Open 24 hours";
		}
		return formatClock(h.openTime) + " – " + formatClock(h.closeTime);
	}

	// Rows from LocationHours (one per open day, 0 = Sunday) -> display rows that merge
	// neighbouring days with the same hours, e.g. { days: "Mon. – Fri.", time: "7:30 am – 7:00 pm" }
	function groupHours(hours) {
		var byDay = [null, null, null, null, null, null, null];
		hours.forEach(function (h) { byDay[h.dayOfWeek] = h; });
		var groups = [];
		byDay.forEach(function (h, day) {
			var text = formatSpan(h);
			var last = groups[groups.length - 1];
			if (last && last.time === text) {
				last.end = day;
			} else {
				groups.push({ start: day, end: day, time: text });
			}
		});
		return groups.map(function (g) {
			return {
				days: g.start === g.end ? DAY_NAMES[g.start] : DAY_SHORT[g.start] + " – " + DAY_SHORT[g.end],
				time: g.time
			};
		});
	}

	function hoursHtml(loc) {
		if (!loc.hours || loc.hours.length === 0) {
			return ""; // no hours on file (which is different from closed every day)
		}
		return '<div class="info-row">' + icon("i-clock")
			+ '<div><span class="visually-hidden">Hours</span><dl class="hours">'
			+ groupHours(loc.hours).map(function (row) {
				return "<dt>" + escapeHtml(row.days) + "</dt><dd>" + escapeHtml(row.time) + "</dd>";
			}).join("")
			+ "</dl></div></div>";
	}

	function renderDetail(loc) {
		detailView.innerHTML = '<div class="detail-card">'
			+ '<button type="button" class="back-button" data-back>' + icon("i-arrow-left") + "Back to Explore</button>"
			+ photoHtml(loc)
			+ '<div class="detail-header">'
			+ '<h2 class="detail-name" tabindex="-1">' + escapeHtml(loc.locationName) + "</h2>"
			+ bookmarkHtml(loc)
			+ "</div>"
			+ '<div class="detail-body">'
			+ ratingHtml(loc)
			+ chipsHtml(loc)
			+ (loc.description ? '<p class="detail-description">' + escapeHtml(loc.description) + "</p>" : "")
			+ '<hr class="detail-divider">'
			+ '<div class="info-row">' + icon("i-pin")
			+ '<address class="address">' + escapeHtml(loc.address) + "<br>"
			+ escapeHtml(loc.city) + ", " + escapeHtml(loc.state) + " " + escapeHtml(loc.zipcode) + "<br>United States</address></div>"
			+ hoursHtml(loc)
			+ '<hr class="detail-divider">'
			// TrojanReviews.mount(...) from the reviews branch can take over this container
			+ '<section id="reviews" class="reviews" aria-label="Reviews">'
			+ '<div class="reviews-header"><h3>Reviews</h3>'
			+ (loc.reviewCount
				? '<a class="view-all" href="reviews.html?locationID=' + loc.locationID + '">View All Reviews' + icon("i-arrow-right") + "</a>"
				: "")
			+ "</div>"
			+ '<ul class="review-list" aria-busy="true"></ul>'
			// Always offered, so spots with no reviews yet (e.g. just approved) can get their first one.
			// reviews.html opens the Write a Review form straight away (or asks logged-out visitors to log in).
			+ '<a class="write-review-link" href="reviews.html?locationID=' + loc.locationID + '&amp;write=1">'
			+ "✎ Write a Review</a>"
			+ "</section>"
			+ "</div></div>";

		loadReviewPreview(loc).then(function (reviews) {
			var list = currentReviewList(loc);
			if (!list) {
				return;
			}
			if (reviews.length === 0) {
				list.outerHTML = '<p class="empty-note">No reviews yet. Be the first to write one!</p>';
				return;
			}
			list.removeAttribute("aria-busy");
			list.innerHTML = reviews.map(reviewHtml).join("");
		}).catch(function (error) {
			console.error("Could not load reviews:", error);
			var list = currentReviewList(loc);
			if (list) {
				list.outerHTML = '<p class="empty-note">Reviews couldn\'t be loaded right now.</p>';
			}
		});
	}

	// The review list for loc, or null if the user has moved on to another spot meanwhile
	function currentReviewList(loc) {
		return selectedId === loc.locationID ? detailView.querySelector(".review-list") : null;
	}

	function reviewHtml(review) {
		var posted = new Date(review.postedTime);
		var postedIso = isNaN(posted.getTime()) ? "" : posted.toISOString();
		return '<li class="review">'
			+ '<div class="review-top">' + icon("i-user", "icon-user")
			+ '<div><span class="review-author">' + escapeHtml(review.username) + "</span>"
			+ (postedIso ? '<time class="review-time" datetime="' + postedIso + '">' + timeAgo(posted) + "</time>" : "")
			+ "</div>"
			+ '<span class="review-stars">' + icon("i-star", "icon-star")
			+ formatRating(review.starRating) + '<span class="visually-hidden"> out of 5 stars</span></span>'
			+ "</div>"
			+ (review.reviewText ? '<p class="review-text">' + escapeHtml(review.reviewText) + "</p>" : "")
			+ "</li>";
	}

	// ---------- selection ----------

	function highlight(id) {
		markersById.forEach(function (marker, markerId) {
			marker.getElement().classList.toggle("is-selected", markerId === id);
			updateMarker(markerId); // puts the selected pin on top
		});
		cardsById.forEach(function (card, cardId) {
			card.classList.toggle("is-selected", cardId === id);
		});
	}

	function selectLocation(id, options) {
		options = options || {};
		var loc = locationsById.get(id);
		if (!loc) {
			return;
		}
		selectedId = id;
		renderDetail(loc);
		exploreView.hidden = true;
		detailView.hidden = false;
		sidebar.scrollTop = 0;
		highlight(id);

		map.panTo([loc.latitude, loc.longitude]);
		history.replaceState(null, "", "?location=" + id);

		if (options.focus !== false) {
			detailView.querySelector(".detail-name").focus({ preventScroll: true });
		}
		if (window.matchMedia("(max-width: 900px)").matches) {
			sidebar.scrollIntoView({ behavior: "smooth", block: "start" });
		}
	}

	function backToExplore() {
		var previousId = selectedId;
		selectedId = null;
		highlight(null);
		detailView.hidden = true;
		detailView.innerHTML = "";
		exploreView.hidden = false;
		history.replaceState(null, "", window.location.pathname);

		// Return keyboard focus to the pin the user came from
		var marker = markersById.get(previousId);
		if (marker) {
			marker.getElement().focus({ preventScroll: true });
		}
	}

	// ---------- favorites ----------

	// Shows a spot as saved or not everywhere it appears: bookmark buttons, its pin and the map key
	function showSaved(id, saved) {
		if (saved) {
			savedIds.add(id);
		} else {
			savedIds.delete(id);
		}
		document.querySelectorAll('[data-bookmark="' + id + '"]').forEach(function (button) {
			button.setAttribute("aria-pressed", String(saved));
			button.title = saved ? "Saved" : "Save";
		});
		updateMarker(id);
		updateLegend();
	}

	// Saves or un-saves right away, then puts it back if the server says no
	function toggleBookmark(id) {
		if (!currentUser) {
			window.location.href = LOGIN_PAGE;
			return;
		}
		if (savingIds.has(id)) {
			return; // wait for the click before this one to finish
		}
		var save = !savedIds.has(id);
		var name = locationsById.has(id) ? locationsById.get(id).locationName : "this spot";
		showSaved(id, save);
		savingIds.add(id);
		sendFavorite(id, save).then(function () {
			showToast(save ? "Saved " + name + "." : "Removed " + name + " from your saved spots.");
		}).catch(function (error) {
			console.error("Could not update favorite:", error);
			showSaved(id, !save);
			if (error.status === 401) {
				setCurrentUser(null);
				showToast("You've been logged out. Log in again to save spots.");
			} else {
				showToast(save ? "Couldn't save " + name + ". Please try again." : "Couldn't remove " + name + ". Please try again.");
			}
		}).then(function () {
			savingIds.delete(id);
		});
	}

	function showToast(message) {
		clearTimeout(toastTimer);
		toast.textContent = message;
		toastTimer = setTimeout(function () { toast.textContent = ""; }, TOAST_TIME);
	}

	// ---------- logged-in user ----------

	// The header link: the user's avatar and name going to their profile, or Log In
	function renderUserChip() {
		var avatar = userChip.querySelector(".avatar");
		var name = userChip.querySelector(".user-name");
		userChip.classList.remove("is-loading");
		userMenuButton.hidden = !currentUser;
		adminLink.hidden = !(currentUser && currentUser.adminStatus);
		if (!currentUser) {
			userMenu.close(false);
			userChip.href = LOGIN_PAGE;
			userChip.setAttribute("aria-label", "Log In"); // the name is hidden on small screens
			avatar.innerHTML = icon("i-user");
			name.textContent = "Log In";
			return;
		}
		var displayName = currentUser.firstName || currentUser.username || "Profile";
		var initial = displayName.charAt(0).toUpperCase();
		userChip.href = PROFILE_PAGE;
		userChip.setAttribute("aria-label", "Your profile (" + displayName + ")");
		userMenuButton.setAttribute("aria-label", "Account menu for " + displayName);
		// The profile picture, or the initial if there isn't one or it won't load
		avatar.textContent = initial;
		if (isImageUrl(currentUser.profilePictureURL)) {
			var picture = document.createElement("img");
			picture.alt = "";
			picture.referrerPolicy = "no-referrer";
			picture.addEventListener("error", function () {
				avatar.textContent = initial;
			});
			picture.src = currentUser.profilePictureURL;
			avatar.textContent = "";
			avatar.appendChild(picture);
		}
		name.textContent = displayName;
	}

	// Logging out (or a session that ran out) clears the saved spots from the page too
	function setCurrentUser(user) {
		currentUser = user;
		renderUserChip();
		if (!user) {
			Array.from(savedIds).forEach(function (id) { showSaved(id, false); });
			document.querySelectorAll("[data-bookmark]").forEach(function (button) {
				button.title = "Log in to save spots";
			});
		}
	}

	// Resolves once the header shows who is logged in and their saved spots are known.
	// Never rejects: if this fails, the map still works as for a logged-out visitor.
	function loadUserAndFavorites() {
		return loadCurrentUser().then(function (user) {
			currentUser = user;
			renderUserChip();
			if (!user) {
				return;
			}
			return loadFavoriteIds().then(function (ids) {
				savedIds = new Set(ids);
			}).catch(function (error) {
				console.error("Could not load favorites:", error);
				showToast("Your saved spots couldn't be loaded right now.");
			});
		}).catch(function (error) {
			console.error("Could not check who is logged in:", error);
			currentUser = null;
			renderUserChip();
		});
	}

	// ---------- showing locations and filtering ----------

	// What the current search and filters are called in messages, or null when there are none
	function matchSubject(query, filtered) {
		if (query && filtered) {
			return "your search and filters";
		}
		if (query) {
			return "“" + query + "”";
		}
		return filtered ? "these filters" : null;
	}

	function emptyMessage(query, filtered) {
		var subject = matchSubject(query, filtered);
		if (!subject) {
			return "No campus spots have been added yet.";
		}
		var hint = query && filtered ? "Try a different name or fewer filters."
			: query ? "Try a different name."
			: "Try removing some.";
		return "No spots match " + subject + ". " + hint;
	}

	// Replaces the pins and cards with these locations. params are the api/locations
	// parameters that found them (none when every location is shown).
	function showLocations(locations, params) {
		var query = params ? params.get("q") : null;
		var filtered = params ? Array.from(params.keys()).some(function (key) { return key !== "q"; }) : false;
		var subject = matchSubject(query, filtered);

		markerLayer.clearLayers();
		locationsById.clear();
		markersById.clear();
		cardsById.clear();
		locations.forEach(function (loc) {
			locationsById.set(loc.locationID, loc);
			addMarker(loc);
		});
		fitToMarkers();
		updateLegend();

		if (locations.length > 0) {
			renderCards(locations);
		} else {
			recommended.innerHTML = '<p class="empty-note">' + escapeHtml(emptyMessage(query, filtered)) + "</p>";
		}
		filterStatus.textContent = !subject ? ""
			: locations.length === 1 ? "1 spot matches " + subject + "."
			: locations.length + " spots match " + subject + ".";
	}

	// One group of checkboxes per tag category (Location Type, Features), from the standard tags
	function renderTagFilters() {
		tagFilters.innerHTML = tagCategories.map(function (category) {
			return '<fieldset class="filter-group">'
				+ "<legend>" + escapeHtml(category.label) + "</legend>"
				+ '<div class="filter-box">'
				+ category.tags.map(function (tag) {
					return '<label class="check">'
						+ '<input type="checkbox" name="' + escapeHtml(category.key) + '" value="' + escapeHtml(tag.value) + '">'
						+ icon(TAG_ICONS[tag.value] || "i-tag") + " " + escapeHtml(tag.label) + "</label>";
				}).join("")
				+ "</div></fieldset>"
				+ '<hr class="rule">';
		}).join("");
	}

	// The search text, checked boxes and star rating as api/locations parameters,
	// e.g. q=library&type=Cafe&feature=Wi-Fi&minRating=4. Each checkbox is named after
	// its category's key, which is also the parameter name.
	function currentFilters() {
		var params = new URLSearchParams();
		var query = searchInput.value.trim();
		if (query) {
			params.set("q", query);
		}
		Array.prototype.forEach.call(filtersForm.elements, function (el) {
			if ((el.type === "checkbox" || el.type === "radio") && el.checked) {
				params.append(el.name, el.value);
			}
		});
		return params;
	}

	function applyFilters() {
		clearTimeout(searchTimer); // a search waiting on the typing delay is covered by this one
		var params = currentFilters();
		var request = ++filterRequest;
		applyButton.disabled = true;
		recommended.setAttribute("aria-busy", "true");
		loadLocations(params).then(function (locations) {
			if (request === filterRequest) {
				showLocations(locations, params);
			}
		}).catch(function (error) {
			console.error("Could not filter locations:", error);
			if (request === filterRequest) {
				filterStatus.textContent = "Couldn't apply filters right now. Please try again.";
			}
		}).then(function () {
			if (request === filterRequest) {
				applyButton.disabled = false;
				recommended.removeAttribute("aria-busy");
			}
		});
	}

	// ---------- events ----------

	document.addEventListener("click", function (event) {
		var bookmark = event.target.closest("[data-bookmark]");
		if (bookmark) {
			toggleBookmark(Number(bookmark.dataset.bookmark));
			return;
		}
		var select = event.target.closest("[data-select]");
		if (select) {
			selectLocation(Number(select.dataset.select));
			return;
		}
		if (event.target.closest("[data-back]")) {
			backToExplore();
		}
	});

	// A photo that can't be loaded (e.g. moved or deleted where it's hosted) falls back to the
	// placeholder. Load errors don't bubble, so listen while they travel down instead.
	document.addEventListener("error", function (event) {
		var figure = event.target.tagName === "IMG" ? event.target.closest("figure[data-fallback-icon]") : null;
		if (figure) {
			figure.outerHTML = placeholderHtml(figure.dataset.fallbackIcon);
		}
	}, true);

	document.addEventListener("keydown", function (event) {
		if (event.key === "Escape" && selectedId !== null) {
			backToExplore();
		}
	});

	filtersForm.addEventListener("submit", function (event) {
		event.preventDefault();
		applyFilters();
	});

	// Search as the user types (also when the box is cleared), once they pause
	searchInput.addEventListener("input", function () {
		clearTimeout(searchTimer);
		searchTimer = setTimeout(applyFilters, SEARCH_DELAY);
	});

	// "reset" fires before the inputs are cleared, so reload on the next tick
	filtersForm.addEventListener("reset", function () {
		setTimeout(applyFilters, 0);
	});

	// ---------- start ----------

	initMap();

	var tagsLoaded = loadTags().then(function (categories) {
		tagCategories = categories;
		renderTagFilters();
	}).catch(function (error) {
		console.error("Could not load tags:", error);
		tagFilters.innerHTML = '<p class="load-error" role="alert">Filters couldn\'t be loaded right now.</p>';
	});

	// Wait for the tags too, so the chips on the cards get their labels, and for the
	// logged-in user's favorites, so saved spots get their pin straight away
	Promise.all([loadLocations(), tagsLoaded, loadUserAndFavorites()]).then(function (results) {
		showLocations(results[0], null);

		// Links like map.html?location=2 open with that spot selected
		var requested = Number(new URLSearchParams(window.location.search).get("location"));
		if (locationsById.has(requested)) {
			selectLocation(requested, { focus: false });
		}
	}).catch(function (error) {
		console.error("Could not load locations:", error);
		recommended.innerHTML = '<p class="load-error" role="alert">'
			+ "Couldn't load campus spots right now. Please refresh the page to try again.</p>";
	});
})();
