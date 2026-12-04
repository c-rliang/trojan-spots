/*
 * Reviews UI for Trojan Spots.
 *
 * How other pages use it (include css/reviews.css and js/reviews.js first):
 *
 *   // Location panel on the map (after a pin is selected):
 *   TrojanReviews.mount(document.getElementById("reviews"), locationID, {
 *       limit: 3,                 // show only the newest 3 (omit to show all)
 *       showViewAll: true,        // "View All Reviews ->" link to reviews.html
 *       onChange: function (summary) {
 *           // summary.averageRating / summary.reviewCount changed: update the panel header
 *       }
 *   });
 *
 *   // Profile page, "My Reviews" rows with Edit / Delete:
 *   TrojanReviews.mountMyReviews(document.getElementById("my-reviews"));
 *
 * All requests go to the ReviewServlet at api/reviews (relative to the app root).
 */
(function () {
	"use strict";

	var API = "api/reviews";
	var MAX_CHARACTERS = 500; // must match ReviewService.MAX_REVIEW_CHARACTERS
	var SORT_LABELS = {
		newest: "Most recent",
		highest: "Best to worst",
		lowest: "Worst to best"
	};

	// ---------- small helpers ----------

	// Counts what a reader sees as one character (emoji, accented letters and any
	// language count as 1), matching ReviewService.countCharacters on the server.
	function countCharacters(text) {
		if (!text) {
			return 0;
		}
		if (typeof Intl !== "undefined" && Intl.Segmenter) {
			var count = 0;
			var segments = new Intl.Segmenter(undefined, { granularity: "grapheme" }).segment(text);
			for (var it = segments[Symbol.iterator](), s = it.next(); !s.done; s = it.next()) {
				count++;
			}
			return count;
		}
		return Array.from(text).length; // older browsers: count code points
	}

	function el(tag, className, text) {
		var node = document.createElement(tag);
		if (className) {
			node.className = className;
		}
		if (text !== undefined && text !== null) {
			node.textContent = text; // textContent, never innerHTML, so review text cannot inject HTML
		}
		return node;
	}

	function starsElement(rating) {
		var wrap = el("span", "ts-stars");
		wrap.setAttribute("aria-label", rating + " out of 5 stars");
		var full = Math.round(rating);
		for (var i = 1; i <= 5; i++) {
			wrap.appendChild(el("span", i <= full ? "ts-star-full" : "ts-star-empty", "★"));
		}
		return wrap;
	}

	function timeAgo(ms) {
		if (!ms) {
			return "";
		}
		var seconds = Math.max(0, Math.floor((Date.now() - ms) / 1000));
		var units = [["year", 31536000], ["month", 2592000], ["week", 604800],
			["day", 86400], ["hour", 3600], ["minute", 60]];
		for (var i = 0; i < units.length; i++) {
			var n = Math.floor(seconds / units[i][1]);
			if (n >= 1) {
				return n + " " + units[i][0] + (n > 1 ? "s" : "") + " ago";
			}
		}
		return "just now";
	}

	function request(method, url, body) {
		var options = { method: method, headers: {}, credentials: "same-origin" };
		if (body !== undefined) {
			options.headers["Content-Type"] = "application/json";
			options.body = JSON.stringify(body);
		}
		return fetch(url, options).then(function (res) {
			return res.json().catch(function () { return {}; }).then(function (data) {
				if (!res.ok) {
					var err = new Error(data.error || ("Request failed (" + res.status + ")"));
					err.status = res.status;
					throw err;
				}
				return data;
			});
		});
	}

	function showMessage(box, text, kind) {
		box.textContent = text || "";
		box.className = "ts-message " + (kind === "info" ? "ts-message-info" : "ts-message-error");
		box.hidden = !text;
	}

	// ---------- add / edit pop-up form ----------

	/*
	 * options: { locationID, locationName, review (when editing), onSaved(data) }
	 */
	function openForm(options) {
		var editing = !!options.review;
		var rating = editing ? options.review.starRating : 0;

		var backdrop = el("div", "ts-modal-backdrop");
		var modal = el("div", "ts-modal");
		modal.setAttribute("role", "dialog");
		modal.setAttribute("aria-modal", "true");
		backdrop.appendChild(modal);

		var title = el("h3", null, editing ? "Edit your review" : "Write a review");
		title.id = "ts-form-title";
		modal.setAttribute("aria-labelledby", title.id);
		modal.appendChild(title);
		if (options.locationName) {
			modal.appendChild(el("p", "ts-modal-location", options.locationName));
		}

		var form = el("form");
		form.noValidate = true;
		modal.appendChild(form);

		var picker = el("fieldset", "ts-star-picker");
		picker.appendChild(el("legend", null, "Your rating"));
		var starButtons = [];
		for (var i = 1; i <= 5; i++) {
			(function (value) {
				var b = el("button", null, "★");
				b.type = "button";
				b.setAttribute("aria-label", value + " star" + (value > 1 ? "s" : ""));
				b.addEventListener("click", function () {
					rating = value;
					paintStars();
				});
				starButtons.push(b);
				picker.appendChild(b);
			})(i);
		}
		form.appendChild(picker);

		function paintStars() {
			starButtons.forEach(function (b, idx) {
				b.classList.toggle("ts-on", idx < rating);
				b.setAttribute("aria-pressed", idx < rating ? "true" : "false");
			});
		}
		paintStars();

		var label = el("label", "ts-label", "Your review (optional)");
		label.htmlFor = "ts-review-text";
		form.appendChild(label);
		var textarea = el("textarea");
		textarea.id = "ts-review-text";
		textarea.placeholder = "What was it like? Quiet? Good coffee? Outlets?";
		textarea.value = editing && options.review.reviewText ? options.review.reviewText : "";
		form.appendChild(textarea);
		var counter = el("div", "ts-counter");
		form.appendChild(counter);

		var message = el("div", "ts-message");
		message.hidden = true;
		form.appendChild(message);

		var buttons = el("div", "ts-modal-buttons");
		var cancel = el("button", "ts-btn ts-btn-secondary", "Cancel");
		cancel.type = "button";
		var submit = el("button", "ts-btn ts-btn-primary", editing ? "Save changes" : "Post review");
		submit.type = "submit";
		buttons.appendChild(cancel);
		buttons.appendChild(submit);
		form.appendChild(buttons);

		function updateCounter() {
			var n = countCharacters(textarea.value.trim());
			counter.textContent = n + " / " + MAX_CHARACTERS + " characters";
			var over = n > MAX_CHARACTERS;
			counter.classList.toggle("ts-over", over);
			if (over) {
				showMessage(message, "Your review is over the " + MAX_CHARACTERS + " character limit.");
			} else if (message.textContent.indexOf("character limit") !== -1) {
				showMessage(message, "");
			}
			submit.disabled = over;
		}
		textarea.addEventListener("input", updateCounter);
		updateCounter();

		function close() {
			document.removeEventListener("keydown", onKey);
			backdrop.remove();
		}
		function onKey(e) {
			if (e.key === "Escape") {
				close();
			}
		}
		document.addEventListener("keydown", onKey);
		cancel.addEventListener("click", close);
		backdrop.addEventListener("click", function (e) {
			if (e.target === backdrop) {
				close();
			}
		});

		form.addEventListener("submit", function (e) {
			e.preventDefault();
			if (rating < 1) {
				showMessage(message, "Please select a star rating.");
				return;
			}
			if (countCharacters(textarea.value.trim()) > MAX_CHARACTERS) {
				showMessage(message, "Your review is over the " + MAX_CHARACTERS + " character limit.");
				return;
			}
			submit.disabled = true;
			var body = { starRating: rating, reviewText: textarea.value };
			var call = editing
				? request("PUT", API + "?reviewID=" + encodeURIComponent(options.review.reviewID), body)
				: request("POST", API, Object.assign({ locationID: options.locationID }, body));
			call.then(function (data) {
				close();
				if (options.onSaved) {
					options.onSaved(data);
				}
			}).catch(function (err) {
				submit.disabled = false;
				showMessage(message, err.message);
			});
		});

		document.body.appendChild(backdrop);
		(starButtons[Math.max(0, rating - 1)] || textarea).focus();
	}

	// ---------- report pop-up (POST api/reports) ----------

	var REPORT_REASONS = ["Spam", "Offensive", "Off-topic", "Inaccurate", "Other"]; // ReportDAO.REASONS
	var REPORT_DETAILS_MAX = 300;

	// options: { review, onReported() }
	function openReportForm(options) {
		var review = options.review;
		var backdrop = el("div", "ts-modal-backdrop");
		var modal = el("div", "ts-modal");
		modal.setAttribute("role", "dialog");
		modal.setAttribute("aria-modal", "true");
		backdrop.appendChild(modal);

		var title = el("h3", null, "Report this review");
		title.id = "ts-report-title";
		modal.setAttribute("aria-labelledby", title.id);
		modal.appendChild(title);
		modal.appendChild(el("p", "ts-modal-location",
			"By " + (review.username || "Anonymous") + ". An admin will take a look."));

		var form = el("form");
		form.noValidate = true;
		modal.appendChild(form);

		var reasonLabel = el("label", "ts-label", "Why are you reporting it?");
		reasonLabel.htmlFor = "ts-report-reason";
		form.appendChild(reasonLabel);
		var reason = el("select", "ts-report-select");
		reason.id = "ts-report-reason";
		var placeholder = el("option", null, "Choose a reason");
		placeholder.value = "";
		reason.appendChild(placeholder);
		REPORT_REASONS.forEach(function (r) {
			var opt = el("option", null, r);
			opt.value = r;
			reason.appendChild(opt);
		});
		form.appendChild(reason);

		var detailsLabel = el("label", "ts-label", "Anything else? (optional)");
		detailsLabel.htmlFor = "ts-report-details";
		form.appendChild(detailsLabel);
		var details = el("textarea");
		details.id = "ts-report-details";
		details.rows = 3;
		details.maxLength = REPORT_DETAILS_MAX * 2; // the real limit is checked below in characters
		form.appendChild(details);
		var counter = el("div", "ts-counter");
		form.appendChild(counter);

		var message = el("div", "ts-message");
		message.hidden = true;
		form.appendChild(message);

		var buttons = el("div", "ts-modal-buttons");
		var cancel = el("button", "ts-btn ts-btn-secondary", "Cancel");
		cancel.type = "button";
		var submit = el("button", "ts-btn ts-btn-danger", "Send report");
		submit.type = "submit";
		buttons.appendChild(cancel);
		buttons.appendChild(submit);
		form.appendChild(buttons);

		function updateCounter() {
			var n = countCharacters(details.value.trim());
			counter.textContent = n + " / " + REPORT_DETAILS_MAX + " characters";
			counter.classList.toggle("ts-over", n > REPORT_DETAILS_MAX);
		}
		details.addEventListener("input", updateCounter);
		updateCounter();

		function close() {
			document.removeEventListener("keydown", onKey);
			backdrop.remove();
		}
		function onKey(e) {
			if (e.key === "Escape") {
				close();
			}
		}
		document.addEventListener("keydown", onKey);
		cancel.addEventListener("click", close);
		backdrop.addEventListener("click", function (e) {
			if (e.target === backdrop) {
				close();
			}
		});

		form.addEventListener("submit", function (e) {
			e.preventDefault();
			if (!reason.value) {
				showMessage(message, "Please choose a reason.");
				reason.focus();
				return;
			}
			if (countCharacters(details.value.trim()) > REPORT_DETAILS_MAX) {
				showMessage(message, "Please keep the details under " + REPORT_DETAILS_MAX + " characters.");
				return;
			}
			submit.disabled = true;
			request("POST", "api/reports", { reviewID: review.reviewID, reason: reason.value, details: details.value })
				.then(function () {
					close();
					if (options.onReported) {
						options.onReported("Thanks for letting us know. An admin will review it.");
					}
				})
				.catch(function (err) {
					if (err.status === 409) { // already reported: nothing more to do
						close();
						if (options.onReported) {
							options.onReported(err.message);
						}
						return;
					}
					submit.disabled = false;
					showMessage(message, err.message);
				});
		});

		document.body.appendChild(backdrop);
		reason.focus();
	}

	function confirmAndDelete(review, onDone, messageBox) {
		if (!window.confirm("Delete your review" + (review.locationName ? " of " + review.locationName : "")
				+ "? This cannot be undone.")) {
			return;
		}
		request("DELETE", API + "?reviewID=" + encodeURIComponent(review.reviewID))
			.then(onDone)
			.catch(function (err) { showMessage(messageBox, err.message); });
	}

	// ---------- location reviews section ----------

	function mount(container, locationID, options) {
		options = options || {};
		var sort = options.sort || "newest";
		var lastData = null;

		container.textContent = "";
		container.classList.add("ts-reviews");

		var header = el("div", "ts-reviews-header");
		var heading = el("h2", null, "Reviews");
		var average = el("div", "ts-average");
		header.appendChild(heading);
		header.appendChild(average);
		container.appendChild(header);

		var controls = el("div", "ts-reviews-header");
		var sortLabel = el("label", "ts-sort", "Sort by ");
		var select = el("select");
		select.setAttribute("aria-label", "Sort reviews");
		Object.keys(SORT_LABELS).forEach(function (key) {
			var opt = el("option", null, SORT_LABELS[key]);
			opt.value = key;
			select.appendChild(opt);
		});
		select.value = sort;
		sortLabel.appendChild(select);
		controls.appendChild(sortLabel);
		if (options.showViewAll) {
			var viewAll = el("a", "ts-view-all", "View All Reviews →");
			viewAll.href = "reviews.html?locationID=" + encodeURIComponent(locationID);
			controls.appendChild(viewAll);
		}
		container.appendChild(controls);

		var message = el("div", "ts-message");
		message.hidden = true;
		container.appendChild(message);

		var list = el("ul", "ts-review-list");
		container.appendChild(list);

		var writeRow = el("div", "ts-write-row");
		var writeButton = el("button", "ts-btn ts-btn-primary", "✎ Write a Review");
		writeButton.type = "button";
		writeRow.appendChild(writeButton);
		container.appendChild(writeRow);

		writeButton.addEventListener("click", function () {
			if (lastData && !lastData.loggedIn) {
				showMessage(message, "Please log in to write a review.", "info");
				return;
			}
			openForm({
				locationID: locationID,
				locationName: lastData ? lastData.locationName : "",
				onSaved: reload
			});
		});

		select.addEventListener("change", function () {
			sort = select.value;
			reload();
		});

		function render(data) {
			lastData = data;
			MAX_CHARACTERS = data.maxCharacters || MAX_CHARACTERS;
			average.textContent = "";
			average.appendChild(el("span", null, data.reviewCount ? data.averageRating.toFixed(1) : "–"));
			average.appendChild(starsElement(data.averageRating));
			average.appendChild(el("span", "ts-count",
				"(" + data.reviewCount + " review" + (data.reviewCount === 1 ? "" : "s") + ")"));

			list.textContent = "";
			var reviews = options.limit ? data.reviews.slice(0, options.limit) : data.reviews;
			if (reviews.length === 0) {
				list.appendChild(el("li", "ts-empty", "No reviews yet. Be the first to write one!"));
			}
			reviews.forEach(function (r) {
				list.appendChild(reviewRow(r));
			});
			if (options.onChange) {
				options.onChange({ averageRating: data.averageRating, reviewCount: data.reviewCount });
			}
		}

		function reviewRow(r) {
			var li = el("li", "ts-review");
			li.dataset.reviewId = r.reviewID;
			var top = el("div", "ts-review-top");
			var who = el("div");
			who.appendChild(el("div", "ts-review-author", r.username || "Anonymous"));
			who.appendChild(el("div", "ts-review-time", timeAgo(r.postedTime) + (r.edited ? " · edited" : "")));
			top.appendChild(who);
			top.appendChild(starsElement(r.starRating));
			li.appendChild(top);
			if (r.reviewText) {
				li.appendChild(el("p", "ts-review-text", r.reviewText));
			}
			if (r.mine) {
				var actions = el("div", "ts-review-actions");
				var edit = el("button", "ts-btn ts-btn-secondary ts-btn-small", "Edit");
				edit.type = "button";
				edit.addEventListener("click", function () {
					openForm({ review: r, locationName: lastData.locationName, onSaved: reload });
				});
				var del = el("button", "ts-btn ts-btn-danger ts-btn-small", "Delete");
				del.type = "button";
				del.addEventListener("click", function () {
					confirmAndDelete(r, reload, message);
				});
				actions.appendChild(edit);
				actions.appendChild(del);
				li.appendChild(actions);
			} else if (lastData && lastData.loggedIn) {
				var reportRow = el("div", "ts-review-actions");
				var report = el("button", "ts-report-link", "Report");
				report.type = "button";
				report.setAttribute("aria-label", "Report " + (r.username || "this") + "'s review");
				report.addEventListener("click", function () {
					openReportForm({
						review: r,
						onReported: function (text) {
							report.disabled = true;
							report.textContent = "Reported";
							showMessage(message, text, "info");
						}
					});
				});
				reportRow.appendChild(report);
				li.appendChild(reportRow);
			}
			return li;
		}

		function reload() {
			showMessage(message, "");
			return request("GET", API + "?locationID=" + encodeURIComponent(locationID)
					+ "&sort=" + encodeURIComponent(sort))
				.then(render)
				.catch(function (err) { showMessage(message, err.message); });
		}

		// options.autoWrite: open the Write a Review form once the reviews load (the map's "Write a Review"
		// button links here with ?write=1). Logged-out visitors get a link to log in instead.
		reload().then(function () {
			if (!options.autoWrite || !lastData) {
				return;
			}
			if (lastData.loggedIn) {
				writeButton.click();
				return;
			}
			showMessage(message, "", "info");
			message.appendChild(document.createTextNode("Please "));
			var login = el("a", null, "log in");
			login.href = "login.html";
			message.appendChild(login);
			message.appendChild(document.createTextNode(" to write a review."));
			message.className = "ts-message ts-message-info";
			message.hidden = false;
		});
		return { reload: reload };
	}

	// ---------- profile: the logged-in user's reviews ----------

	function mountMyReviews(container) {
		container.textContent = "";
		container.classList.add("ts-reviews");
		var message = el("div", "ts-message");
		message.hidden = true;
		var list = el("ul", "ts-review-list");
		container.appendChild(message);
		container.appendChild(list);

		function render(data) {
			list.textContent = "";
			if (data.reviews.length === 0) {
				list.appendChild(el("li", "ts-empty", "You haven't written any reviews yet."));
			}
			data.reviews.forEach(function (r) {
				var li = el("li", "ts-review");
				li.dataset.reviewId = r.reviewID;
				var row = el("div", "ts-my-review");
				var info = el("div");
				info.appendChild(el("div", "ts-place", r.locationName));
				if (r.reviewText) {
					info.appendChild(el("p", "ts-review-text", r.reviewText));
				}
				row.appendChild(info);
				row.appendChild(starsElement(r.starRating));
				var actions = el("div", "ts-review-actions");
				var edit = el("button", "ts-btn ts-btn-secondary ts-btn-small", "Edit");
				edit.type = "button";
				edit.addEventListener("click", function () {
					openForm({ review: r, locationName: r.locationName, onSaved: reload });
				});
				var del = el("button", "ts-btn ts-btn-danger ts-btn-small", "Delete");
				del.type = "button";
				del.addEventListener("click", function () {
					confirmAndDelete(r, reload, message);
				});
				actions.appendChild(edit);
				actions.appendChild(del);
				row.appendChild(actions);
				li.appendChild(row);
				list.appendChild(li);
			});
		}

		function reload() {
			showMessage(message, "");
			return request("GET", API + "?mine=true")
				.then(render)
				.catch(function (err) { showMessage(message, err.message); });
		}

		reload();
		return { reload: reload };
	}

	window.TrojanReviews = {
		mount: mount,
		mountMyReviews: mountMyReviews,
		openForm: openForm,
		countCharacters: countCharacters
	};
})();
