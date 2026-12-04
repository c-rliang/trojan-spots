/*
 * Admin dashboard: location requests, locations and reviews, all loaded from the server.
 *
 *   GET/PUT        locationRequests                 requests; approve (with a map pin) or deny
 *   GET            api/locations                    every location
 *   PUT/DELETE     api/locations?locationID=...     edit or delete a location
 *   GET            api/reviews?all=true             every review
 *   DELETE         api/reviews?reviewID=...         delete a review
 *   GET            api/reports                      open reports of reviews
 *   DELETE         api/reports?reviewID=...         dismiss a review's reports
 *
 * The server only answers these for admins; everyone else sees "Admins only" here.
 * Everything from the database is added to the page as text (never as HTML), because location
 * requests and reviews are written by users.
 */

const LOGIN_PAGE = "login.html";
const USC_CENTER = [34.0224, -118.2851];

let locationRequests = [];
let locations = [];
let reviews = [];
let tagCategories = []; // from api/tags: the types and features, with the names shown on the site
const tagLabels = {};   // "Restaurant" -> "Food"

// talking to the server -------------------------------------------

// Resolves with the JSON body, rejects with the server's message. If the login ran out the
// visitor goes to the login page, and if they aren't an admin the page says so; either way
// the promise never settles, so no error message flashes up first.
async function api(method, url, body) {
    const options = {
        method: method,
        headers: { "Accept": "application/json" }
    };

    if (body !== undefined) {
        options.headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(body);
    }

    const response = await fetch(url, options);
    const data = await response.json().catch(() => ({}));

    if (response.status === 401) {
        window.location.href = LOGIN_PAGE;
        return new Promise(() => {});
    }
    if (response.status === 403 && (data.error || data.message) === "Admin access required.") {
        showAccessMessage();
        return new Promise(() => {});
    }
    if (!response.ok) {
        throw new Error(data.error || data.message || `Request failed (${response.status}).`);
    }
    return data;
}

// small helpers ----------------------------------------------------

// A new element with an optional class and text (text, never HTML)
function el(tag, className, text) {
    const element = document.createElement(tag);
    if (className) {
        element.className = className;
    }
    if (text !== undefined && text !== null) {
        element.textContent = text;
    }
    return element;
}

// <p><span class="label">Address:</span> 3607 Trousdale Pkwy</p>
function detail(label, value) {
    const line = el("p");
    line.append(el("span", "label", label), " ", value);
    return line;
}

function isWebUrl(url) {
    return /^https?:\/\//i.test(url || "");
}

// A link that opens in a new tab, or plain text if it isn't a web address
function externalLink(url, text) {
    if (!isWebUrl(url)) {
        return document.createTextNode(text || url || "");
    }
    const link = el("a", null, text || url);
    link.href = url;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    return link;
}

// A request's photo link; the photo is optional
function photoLink(url) {
    return isWebUrl(url) ? externalLink(url, "Open the photo link") : document.createTextNode("None");
}

function fullAddress(place) {
    return `${place.address}, ${place.city}, ${place.state} ${place.zipcode}`;
}

function formatDate(ms) {
    return ms
        ? new Date(ms).toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" })
        : "";
}

function tagLabel(value) {
    return tagLabels[value] || value;
}

function plural(count, word) {
    return `${count} ${word}${count === 1 ? "" : "s"}`;
}

function showListError(listId, message, error) {
    console.error(message, error);
    const list = document.getElementById(listId);
    list.textContent = "";
    list.append(el("p", "load-error", message));
}

// The message line above the lists: kind is "success" or "error"
function showMessage(text, kind) {
    const message = document.getElementById("admin-message");
    message.textContent = text || "";
    message.className = "admin-message" + (kind ? " is-" + kind : "");
    message.hidden = !text;
}

// tab navigation -------------------------------------------

const tabButtons = document.querySelectorAll(".tab-button");
const tabContents = document.querySelectorAll(".tab-content");

tabButtons.forEach((button) => {
    button.addEventListener("click", () => {

        const selectedTab = button.dataset.tab;

        tabButtons.forEach((currentButton) => {
            currentButton.classList.remove("active");
        });

        tabContents.forEach((content) => {
            content.classList.remove("active");
        });

        button.classList.add("active");

        document.getElementById(selectedTab).classList.add("active");
    });
});

// pop-up windows ----------------------------------------------

let focusBeforeModal = null;

function openModal(id) {
    focusBeforeModal = document.activeElement;
    const modal = document.getElementById(id);
    modal.classList.remove("hidden");
    const first = modal.querySelector("input:not([type=hidden]), textarea, button.primary-button");
    if (first) {
        first.focus();
    }
}

function closeModal(id) {
    document.getElementById(id).classList.add("hidden");
    if (focusBeforeModal && document.contains(focusBeforeModal)) {
        focusBeforeModal.focus();
    }
}

document.querySelectorAll(".modal").forEach((modal) => {
    // the X and Cancel buttons, or a click on the dark background
    modal.addEventListener("click", (event) => {
        if (event.target === modal || event.target.closest("[data-close-modal]")) {
            closeModal(modal.id);
        }
    });
});

document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") {
        return;
    }
    const open = document.querySelector(".modal:not(.hidden)");
    if (open) {
        closeModal(open.id);
    }
});

// map for placing a pin (approving a request, editing a location) ----------

function createPinPicker(mapId, coordinatesId) {
    let map = null;
    let marker = null;
    const coordinates = document.getElementById(coordinatesId);

    function describe() {
        if (!marker) {
            coordinates.textContent = "No pin placed yet.";
            return;
        }
        const point = marker.getLatLng();
        coordinates.textContent = `Pin at ${point.lat.toFixed(6)}, ${point.lng.toFixed(6)}`;
    }

    function place(point) {
        if (marker) {
            marker.setLatLng(point);
        } else {
            marker = L.marker(point, { draggable: true, title: "Location pin" }).addTo(map);
            marker.on("dragend", describe);
        }
        describe();
    }

    return {
        // Call once the pop-up is showing (the map needs to know its size). point: [lat, lng] or null.
        show(point) {
            if (typeof L === "undefined") {
                coordinates.textContent = "The map couldn't load. Check the internet connection and refresh.";
                return;
            }
            if (!map) {
                map = L.map(mapId);
                L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
                    maxZoom: 19,
                    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
                }).addTo(map);
                map.on("click", (event) => place(event.latlng));
            }
            map.invalidateSize();
            if (marker) {
                marker.remove();
                marker = null;
            }
            if (point) {
                map.setView(point, 17);
                place(point);
            } else {
                map.setView(USC_CENTER, 16);
                describe();
            }
        },

        // {lat, lng} rounded to what the database keeps, or null if no pin was placed
        point() {
            if (!marker) {
                return null;
            }
            const point = marker.getLatLng();
            return { lat: Number(point.lat.toFixed(6)), lng: Number(point.lng.toFixed(6)) };
        }
    };
}

const approvePicker = createPinPicker("approve-map", "approve-coordinates");
const editPicker = createPinPicker("edit-map", "edit-coordinates");

// location requests ----------------------------------------

const requestStatus = document.getElementById("request-status");

requestStatus.addEventListener("change", loadLocationRequests);

function displayLocationRequests() {

    const requestList = document.getElementById("request-list");
    const requestCount = document.getElementById("request-count");
    const status = requestStatus.value;

    requestList.textContent = "";
    requestCount.textContent = `${locationRequests.length} ${status}`;

    if (locationRequests.length === 0) {
        requestList.append(el("p", null, `There are currently no ${status.toLowerCase()} location requests.`));
        return;
    }

    locationRequests.forEach((request) => {

        const card = el("div", "admin-card");
        const info = el("div", "card-info");

        info.append(
            el("h3", null, request.locationName),
            detail("Submitted by:", `${request.requesterUsername} on ${formatDate(request.createdTime)}`),
            detail("Address:", fullAddress(request)),
            detail("Type:", request.locationTypes.map(tagLabel).join(", ")),
            detail("Photo:", photoLink(request.imageURL)),
            detail("Status:", request.reviewStatus)
        );
        card.append(info);

        if (request.reviewStatus === "Pending") {
            const actions = el("div", "card-actions");

            const approveButton = el("button", "approve-button", "Approve");
            approveButton.type = "button";
            approveButton.addEventListener("click", () => approveRequest(request));

            const denyButton = el("button", "danger-button", "Deny");
            denyButton.type = "button";
            denyButton.addEventListener("click", () => denyRequest(request));

            actions.append(approveButton, denyButton);
            card.append(actions);
        }

        requestList.append(card);
    });
}


// approve location reqs ------------------------------
// Opens a window with a map showing the pin the requester placed; the admin can move it before
// approving. (Requests sent before the form had a map have no pin, so the admin places one.)

let requestToApprove = null;

function approveRequest(request) {
    requestToApprove = request;

    document.getElementById("approve-name").textContent = request.locationName;
    document.getElementById("approve-address").textContent = fullAddress(request);
    const image = document.getElementById("approve-image");
    image.textContent = "";
    image.append(el("span", "label", "Photo: "), photoLink(request.imageURL));
    document.getElementById("approve-message").textContent = "";

    const hasPin = request.latitude != null && request.longitude != null;
    document.getElementById("approve-hint").textContent = hasPin
        ? `This is where ${request.requesterUsername} placed the pin. Drag it or click the map to move it if it's off.`
        : "This request has no pin yet. Click the map where this spot is to place one (drag the pin to adjust).";

    openModal("approve-modal");
    approvePicker.show(hasPin ? [request.latitude, request.longitude] : null);
}

document.getElementById("approve-form").addEventListener("submit", async (event) => {
    event.preventDefault();

    const request = requestToApprove;
    const message = document.getElementById("approve-message");
    const point = approvePicker.point();

    if (!request) {
        return;
    }
    if (!point) {
        message.textContent = "Click the map to place the pin first.";
        return;
    }

    const submitButton = event.target.querySelector("[type=submit]");
    submitButton.disabled = true;

    try {
        await api("PUT", "locationRequests", {
            requestID: request.requestID,
            action: "approve",
            latitude: point.lat,
            longitude: point.lng
        });
        closeModal("approve-modal");
        showMessage(`${request.locationName} was approved and is now on the map.`, "success");
        await Promise.all([loadLocationRequests(), loadLocations()]);
    }
    catch (error) {
        console.error(error);
        message.textContent = error.message || "Unable to approve location request.";
    }
    finally {
        submitButton.disabled = false;
    }
});

// deny location req ------------------------------------
async function denyRequest(request) {
    const confirmed = confirm(
        `Deny the request for ${request.locationName}? It won't be added to the map.`
    );

    if (!confirmed) {
        return;
    }

    try {
        await api("PUT", "locationRequests", {
            requestID: request.requestID,
            action: "reject"
        });
        showMessage(`The request for ${request.locationName} was denied.`, "success");
        await loadLocationRequests();
    }
    catch (error) {
        console.error(error);
        showMessage(error.message || "Unable to deny location request.", "error");
    }
}

// load location requests from backend ---------------------------------
async function loadLocationRequests() {
    try {
        locationRequests = await api("GET", "locationRequests?status=" + encodeURIComponent(requestStatus.value));
        displayLocationRequests();
    }
    catch (error) {
        showListError("request-list", "Location requests couldn't be loaded right now.", error);
    }
}


// locations ----------------------------------------------

function ratingText(location) {
    return location.reviewCount
        ? `${location.averageRating.toFixed(1)} ★ (${plural(location.reviewCount, "review")})`
        : "No reviews yet";
}

function displayLocations(locationList = locations) {

    const locationListElement = document.getElementById("location-list");
    locationListElement.textContent = "";

    if (locationList.length === 0) {
        locationListElement.append(el("p", null, "No locations found."));
        return;
    }

    locationList.forEach((location) => {
        const card = el("div", "admin-card");
        const info = el("div", "card-info");

        const title = el("h3");
        const mapLink = el("a", null, location.locationName);
        mapLink.href = "map.html?location=" + location.locationID;
        title.append(mapLink);

        const tags = el("div", "tags");
        location.locationTypes.forEach((type) => tags.append(el("span", "tag", tagLabel(type))));
        location.features.forEach((feature) => tags.append(el("span", "tag feature-tag", tagLabel(feature))));

        info.append(
            title,
            detail("Address:", fullAddress(location)),
            detail("Average Rating:", ratingText(location)),
            tags
        );

        const actions = el("div", "card-actions");

        const editButton = el("button", "edit-button", "Edit");
        editButton.type = "button";
        editButton.addEventListener("click", () => openLocationModal(location));

        const deleteButton = el("button", "danger-button", "Delete");
        deleteButton.type = "button";
        deleteButton.addEventListener("click", () => deleteLocation(location));

        actions.append(editButton, deleteButton);
        card.append(info, actions);

        locationListElement.append(card);
    });
}

async function loadLocations() {
    try {
        const data = await api("GET", "api/locations");
        locations = data.locations;
        filterLocations();
    }
    catch (error) {
        showListError("location-list", "Locations couldn't be loaded right now.", error);
    }
}

//location search ------------------------------------------------------

const locationSearch = document.getElementById("location-search");

function filterLocations() {
    const search = locationSearch.value.trim().toLowerCase();
    const filteredLocations = locations.filter((location) => {
        return (location.locationName.toLowerCase().includes(search)
            || fullAddress(location).toLowerCase().includes(search)
            || location.locationTypes.some((type) => tagLabel(type).toLowerCase().includes(search)));
    });
    displayLocations(filteredLocations);
}

locationSearch.addEventListener("input", filterLocations);

// edit location window ----------------------------------------------

// Checkboxes for every standard type or feature (from api/tags), ticked if the location has it
function fillCheckboxes(containerId, categoryKey, chosen) {
    const container = document.getElementById(containerId);
    container.textContent = "";
    const category = tagCategories.find((c) => c.key === categoryKey);
    (category ? category.tags : []).forEach((tag) => {
        const label = el("label", "checkbox-label");
        const box = el("input");
        box.type = "checkbox";
        box.value = tag.value;
        box.checked = chosen.includes(tag.value);
        label.append(box, " " + tag.label);
        container.append(label);
    });
}

function checkedValues(containerId) {
    return Array.from(document.querySelectorAll(`#${containerId} input:checked`)).map((box) => box.value);
}

function openLocationModal(location) {
    document.getElementById("edit-location-id").value = location.locationID;
    document.getElementById("edit-location-name").value = location.locationName;
    document.getElementById("edit-location-address").value = location.address;
    document.getElementById("edit-location-zipcode").value = location.zipcode;
    document.getElementById("edit-location-description").value = location.description || "";
    fillCheckboxes("edit-location-types", "type", location.locationTypes);
    fillCheckboxes("edit-location-features", "feature", location.features);
    document.getElementById("edit-message").textContent = "";

    openModal("edit-location-modal");
    editPicker.show([location.latitude, location.longitude]);
}


// close edit location menu
function closeLocationModal() {
    closeModal("edit-location-modal");
}


// save edit location ---------------------------------------------

document.getElementById("edit-location-form").addEventListener("submit", async (event) => {
    event.preventDefault();

    const message = document.getElementById("edit-message");
    const locationID = Number(document.getElementById("edit-location-id").value);
    const types = checkedValues("edit-location-types");
    const point = editPicker.point();

    if (types.length === 0) {
        message.textContent = "Pick at least one location type.";
        return;
    }
    if (!point) {
        message.textContent = "Place the location on the map.";
        return;
    }

    const submitButton = event.target.querySelector("[type=submit]");
    submitButton.disabled = true;

    try {
        const data = await api("PUT", "api/locations?locationID=" + encodeURIComponent(locationID), {
            locationName: document.getElementById("edit-location-name").value,
            address: document.getElementById("edit-location-address").value,
            zipcode: document.getElementById("edit-location-zipcode").value,
            latitude: point.lat,
            longitude: point.lng,
            locationTypes: types,
            features: checkedValues("edit-location-features"),
            description: document.getElementById("edit-location-description").value
        });
        closeLocationModal();
        showMessage(`Saved your changes to ${data.location.locationName}.`, "success");
        await Promise.all([loadLocations(), loadReviews()]); // reviews show the location's name
    }
    catch (error) {
        console.error(error);
        message.textContent = error.message || "Unable to save this location.";
    }
    finally {
        submitButton.disabled = false;
    }
});


// delete location ------------------------------------------

async function deleteLocation(location) {

    const reviewNote = location.reviewCount ? ` and its ${plural(location.reviewCount, "review")}` : "";
    const confirmed = confirm(
        `Delete ${location.locationName}${reviewNote}? It will also disappear from everyone's favorites. `
        + "This can't be undone."
    );
    if (!confirmed) {
        return;
    }

    try {
        await api("DELETE", "api/locations?locationID=" + encodeURIComponent(location.locationID));
        showMessage(`${location.locationName} was deleted.`, "success");
        await Promise.all([loadLocations(), loadReviews()]);
    }
    catch (error) {
        console.error(error);
        showMessage(error.message || "Unable to delete this location.", "error");
    }
}

// reviews -------------------------------------------------------

function displayReviews(reviewList = reviews) {

    const reviewListElement = document.getElementById("review-list");
    reviewListElement.textContent = "";

    if (reviewList.length === 0) {
        reviewListElement.append(el("p", null, "No reviews found."));
        return;
    }

    reviewList.forEach((review) => {
        const card = el("div", "admin-card");
        const info = el("div", "card-info");

        const stars = el("span", "stars", "★".repeat(review.starRating) + "☆".repeat(5 - review.starRating));
        stars.setAttribute("aria-label", `${review.starRating} out of 5 stars`);

        const posted = formatDate(review.postedTime) + (review.edited ? " (edited)" : "");

        info.append(
            el("h3", null, review.locationName),
            detail("Reviewer:", review.username),
            detail("Rating:", stars),
            detail("Posted:", posted),
            review.reviewText
                ? el("p", "review-comment", `"${review.reviewText}"`)
                : el("p", "review-comment no-text", "No written review.")
        );

        const reports = reportsByReview[review.reviewID] || [];
        if (reports.length) {
            card.classList.add("is-reported");
            info.prepend(el("span", "report-badge", `Reported ${plural(reports.length, "time")}`));
            const list = el("ul", "report-list");
            reports.forEach((report) => {
                const item = el("li");
                item.append(el("strong", null, report.reason), ` by ${report.reporter}, ${formatDate(report.createdTime)}`);
                if (report.details) {
                    item.append(el("p", "report-details", `"${report.details}"`));
                }
                list.append(item);
            });
            info.append(list);
        }

        const actions = el("div", "card-actions");
        if (reports.length) {
            const dismissButton = el("button", "secondary-button", "Dismiss Reports");
            dismissButton.type = "button";
            dismissButton.addEventListener("click", () => dismissReports(review));
            actions.append(dismissButton);
        }
        const deleteButton = el("button", "danger-button", "Delete Review");
        deleteButton.type = "button";
        deleteButton.addEventListener("click", () => deleteReview(review));
        actions.append(deleteButton);

        card.append(info, actions);
        reviewListElement.append(card);
    });
}

// Open reports (GET api/reports), grouped by review: { reviewID: [report, ...] }
let reportsByReview = {};

async function loadReviews() {
    try {
        const [reviewData, reportData] = await Promise.all([
            api("GET", "api/reviews?all=true"),
            api("GET", "api/reports")
        ]);
        reviews = reviewData.reviews;
        reportsByReview = {};
        reportData.reports.forEach((report) => {
            (reportsByReview[report.reviewID] = reportsByReview[report.reviewID] || []).push(report);
        });
        const reportedCount = reviews.filter((review) => reportsByReview[review.reviewID]).length;
        document.getElementById("report-count").textContent = `${reportedCount} reported`;
        filterReviews();
    }
    catch (error) {
        showListError("review-list", "Reviews couldn't be loaded right now.", error);
    }
}

// dismiss reports --------------------------------------------
async function dismissReports(review) {
    try {
        await api("DELETE", "api/reports?reviewID=" + encodeURIComponent(review.reviewID));
        showMessage(`Dismissed the reports on ${review.username}'s review of ${review.locationName}.`, "success");
        await loadReviews();
    }
    catch (error) {
        console.error(error);
        showMessage(error.message || "Unable to dismiss these reports.", "error");
    }
}


// search reviews -------------------------------------------------

const reviewSearch = document.getElementById("review-search");
const reviewFilter = document.getElementById("review-filter");

function filterReviews() {
    const search = reviewSearch.value.trim().toLowerCase();
    const reportedOnly = reviewFilter.value === "reported";
    const filteredReviews = reviews.filter((review) => {
        if (reportedOnly && !reportsByReview[review.reviewID]) {
            return false;
        }
        return (review.username.toLowerCase().includes(search)
            || review.locationName.toLowerCase().includes(search)
            || (review.reviewText || "").toLowerCase().includes(search));
    });
    displayReviews(filteredReviews);
}

reviewSearch.addEventListener("input", filterReviews);
reviewFilter.addEventListener("change", filterReviews);


// delete review --------------------------------------------
async function deleteReview(review) {

    const confirmed = confirm(
        `Delete ${review.username}'s review of ${review.locationName}? This can't be undone.`
    );
    if (!confirmed) {
        return;
    }

    try {
        await api("DELETE", "api/reviews?reviewID=" + encodeURIComponent(review.reviewID));
        showMessage(`Deleted ${review.username}'s review of ${review.locationName}.`, "success");
        await Promise.all([loadReviews(), loadLocations()]); // the location's average changed
    }
    catch (error) {
        console.error(error);
        showMessage(error.message || "Unable to delete this review.", "error");
    }
}

// who is logged in -------------------------------------------------

// The picture if there is one (falling back to the initial if it won't load), else the initial
function fillAvatar(avatar, user, initial) {
    avatar.textContent = initial;
    if (!user.profilePictureURL) {
        return;
    }
    const picture = el("img");
    picture.alt = "";
    picture.referrerPolicy = "no-referrer";
    picture.addEventListener("error", () => {
        avatar.textContent = initial;
    });
    picture.src = user.profilePictureURL;
    avatar.textContent = "";
    avatar.append(picture);
}

function showUser(user) {
    const displayName = user.firstName || user.username;
    const initial = displayName.charAt(0).toUpperCase();
    document.getElementById("nav-name").textContent = displayName;
    document.getElementById("nav-role").hidden = !user.adminStatus;
    fillAvatar(document.getElementById("nav-avatar"), user, initial);
    fillAvatar(document.getElementById("large-avatar"), user, initial);
    document.getElementById("user-menu-button").setAttribute("aria-label", "Account menu for " + displayName);
}

// For anyone who isn't an admin (or stops being one)
function showAccessMessage() {
    document.getElementById("dashboard").hidden = true;
    document.querySelector(".admin-header").hidden = true;
    document.getElementById("access-message").hidden = false;
    document.querySelectorAll(".modal").forEach((modal) => modal.classList.add("hidden"));
}

TrojanUserMenu.attach(
    document.getElementById("user-menu-button"),
    document.getElementById("user-menu"),
    { onLoggedOut: () => window.location.href = "map.html" });

// type and feature names, e.g. Restaurant shows as Food
async function loadTags() {
    try {
        const data = await api("GET", "api/tags");
        tagCategories = data.categories || [];
        tagCategories.forEach((category) => {
            category.tags.forEach((tag) => {
                tagLabels[tag.value] = tag.label;
            });
        });
    }
    catch (error) {
        console.error("Could not load tag names:", error); // the raw names show instead
    }
}

//init page load: only admins see the dashboard
async function init() {
    let me;
    try {
        me = await api("GET", "api/me");
    }
    catch (error) {
        console.error(error);
        showAccessMessage();
        document.querySelector("#access-message p").textContent =
            "Couldn't check your login right now. Please refresh the page.";
        return;
    }

    if (!me.loggedIn) {
        window.location.href = LOGIN_PAGE;
        return;
    }

    showUser(me.user);

    if (!me.user.adminStatus) {
        showAccessMessage();
        return;
    }

    document.getElementById("dashboard").hidden = false;
    await loadTags();
    loadLocationRequests();
    loadLocations();
    loadReviews();
}

init();
