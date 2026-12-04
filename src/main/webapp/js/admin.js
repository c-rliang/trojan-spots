let locationRequests = [];
let locations = [];
let reviews = [];

const API = {
    locationRequests: "locationRequests",
    locations: "api/locations",
    reviews: "api/reviews"
};

async function readJson(response) {
    let data = {};
    try {
        data = await response.json();
    } catch (error) {
        // A server error page may not contain JSON.
    }
    if (!response.ok) {
        throw new Error(data.error || data.message || `Request failed (${response.status}).`);
    }
    return data;
}

function escapeHtml(value) {
    return String(value ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

// tab navigation -------------------------------------------------

const tabButtons = document.querySelectorAll(".tab-button");
const tabContents = document.querySelectorAll(".tab-content");

tabButtons.forEach((button) => {
    button.addEventListener("click", () => {
        const selectedTab = button.dataset.tab;
        tabButtons.forEach((currentButton) => currentButton.classList.remove("active"));
        tabContents.forEach((content) => content.classList.remove("active"));
        button.classList.add("active");
        document.getElementById(selectedTab).classList.add("active");
    });
});

// location requests ----------------------------------------------

function displayLocationRequests() {
    const requestList = document.getElementById("request-list");
    const requestCount = document.getElementById("request-count");
    requestList.innerHTML = "";
    requestCount.textContent = `${locationRequests.length} Pending`;

    if (locationRequests.length === 0) {
        requestList.innerHTML = "<p>There are currently no pending location requests.</p>";
        return;
    }

    locationRequests.forEach((request) => {
        const card = document.createElement("div");
        card.className = "admin-card";
        const types = Array.isArray(request.locationTypes) ? request.locationTypes.join(", ") : "";
        card.innerHTML = `
            <div class="card-info">
                <h3>${escapeHtml(request.locationName)}</h3>
                <p><span class="label">Submitted by:</span> ${escapeHtml(request.requesterUsername)}</p>
                <p><span class="label">Address:</span>
                    ${escapeHtml(request.address)}, ${escapeHtml(request.city)},
                    ${escapeHtml(request.state)} ${escapeHtml(request.zipcode)}</p>
                <p><span class="label">Type:</span> ${escapeHtml(types)}</p>
                <p><span class="label">Status:</span> ${escapeHtml(request.reviewStatus)}</p>
            </div>
            <div class="card-actions">
                <button class="approve-button" onclick="approveRequest(${request.requestID})">Approve</button>
                <button class="danger-button" onclick="denyRequest(${request.requestID})">Deny</button>
            </div>`;
        requestList.appendChild(card);
    });
}

async function loadLocationRequests() {
    const response = await fetch(API.locationRequests);
    locationRequests = await readJson(response);
    displayLocationRequests();
}

async function approveRequest(requestID) {
    const request = locationRequests.find((item) => item.requestID === requestID);
    if (!request || !confirm(`Approve ${request.locationName} and add it to Trojan Spots?`)) {
        return;
    }
    if (request.latitude == null || request.longitude == null) {
        alert("This request does not have map coordinates yet and cannot be approved.");
        return;
    }
    try {
        const response = await fetch(API.locationRequests, {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                requestID,
                action: "approve",
                latitude: request.latitude,
                longitude: request.longitude
            })
        });
        await readJson(response);
        await Promise.all([loadLocationRequests(), loadLocations()]);
        alert(`${request.locationName} was approved.`);
    } catch (error) {
        console.error(error);
        alert(error.message || "Unable to approve location request.");
    }
}

async function denyRequest(requestID) {
    if (!confirm("Are you sure you want to deny this location request?")) {
        return;
    }
    try {
        const response = await fetch(API.locationRequests, {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ requestID, action: "reject" })
        });
        await readJson(response);
        await loadLocationRequests();
    } catch (error) {
        console.error(error);
        alert(error.message || "Unable to deny location request.");
    }
}

// locations ------------------------------------------------------

function locationTypeText(location) {
    return Array.isArray(location.locationTypes) ? location.locationTypes.join(", ") : "";
}

function displayLocations(locationList = locations) {
    const locationListElement = document.getElementById("location-list");
    locationListElement.innerHTML = "";

    if (locationList.length === 0) {
        locationListElement.innerHTML = "<p>No locations found.</p>";
        return;
    }

    locationList.forEach((location) => {
        const card = document.createElement("div");
        card.className = "admin-card";
        card.innerHTML = `
            <div class="card-info">
                <h3>${escapeHtml(location.locationName)}</h3>
                <p><span class="label">Address:</span> ${escapeHtml(location.address)}</p>
                <p><span class="label">Average Rating:</span> ${Number(location.averageRating).toFixed(2)} ★</p>
                <span class="tag">${escapeHtml(locationTypeText(location))}</span>
            </div>
            <div class="card-actions">
                <button class="edit-button" onclick="openLocationModal(${location.locationID})">Edit</button>
                <button class="danger-button" onclick="deleteLocation(${location.locationID})">Delete</button>
            </div>`;
        locationListElement.appendChild(card);
    });
}

async function loadLocations() {
    const response = await fetch(API.locations);
    locations = await readJson(response);
    displayLocations();
}

const locationSearch = document.getElementById("location-search");
if (locationSearch) {
    locationSearch.addEventListener("input", function () {
        const search = this.value.toLowerCase();
        displayLocations(locations.filter((location) =>
            location.locationName.toLowerCase().includes(search)
            || locationTypeText(location).toLowerCase().includes(search)
            || location.address.toLowerCase().includes(search)));
    });
}

function openLocationModal(locationID) {
    const location = locations.find((item) => item.locationID === locationID);
    if (!location) {
        return;
    }
    document.getElementById("edit-location-id").value = location.locationID;
    document.getElementById("edit-location-name").value = location.locationName;
    document.getElementById("edit-location-type").value = locationTypeText(location);
    document.getElementById("edit-location-address").value = location.address;
    document.getElementById("edit-location-modal").classList.remove("hidden");
}

function closeLocationModal() {
    document.getElementById("edit-location-modal").classList.add("hidden");
}

function normalizeLocationTypes(value) {
    const allowed = new Map([
        ["restaurant", "Restaurant"],
        ["study spot", "Study Spot"],
        ["cafe", "Cafe"]
    ]);
    return value.split(",")
        .map((type) => allowed.get(type.trim().toLowerCase()))
        .filter(Boolean);
}

const editLocationForm = document.getElementById("edit-location-form");
if (editLocationForm) {
    editLocationForm.addEventListener("submit", async function (event) {
        event.preventDefault();
        const locationID = Number(document.getElementById("edit-location-id").value);
        const locationName = document.getElementById("edit-location-name").value.trim();
        const address = document.getElementById("edit-location-address").value.trim();
        const rawTypes = document.getElementById("edit-location-type").value;
        const locationTypes = normalizeLocationTypes(rawTypes);

        if (!locationName || !address || locationTypes.length === 0) {
            alert("Enter a name, address, and at least one valid type: Restaurant, Study Spot, or Cafe.");
            return;
        }

        try {
            const response = await fetch(`${API.locations}?locationID=${locationID}`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ locationName, address, locationTypes })
            });
            const updated = await readJson(response);
            const index = locations.findIndex((location) => location.locationID === locationID);
            if (index >= 0) {
                locations[index] = updated;
            }
            displayLocations();
            closeLocationModal();
        } catch (error) {
            console.error(error);
            alert(error.message || "Unable to update location.");
        }
    });
}

async function deleteLocation(locationID) {
    const location = locations.find((item) => item.locationID === locationID);
    if (!location || !confirm(`Are you sure you want to delete ${location.locationName}?`)) {
        return;
    }
    try {
        const response = await fetch(`${API.locations}?locationID=${locationID}`, { method: "DELETE" });
        await readJson(response);
        locations = locations.filter((item) => item.locationID !== locationID);
        displayLocations();
    } catch (error) {
        console.error(error);
        alert(error.message || "Unable to delete location.");
    }
}

// reviews --------------------------------------------------------

function displayReviews(reviewList = reviews) {
    const reviewListElement = document.getElementById("review-list");
    reviewListElement.innerHTML = "";

    if (reviewList.length === 0) {
        reviewListElement.innerHTML = "<p>No reviews found.</p>";
        return;
    }

    reviewList.forEach((review) => {
        const card = document.createElement("div");
        card.className = "admin-card";
        card.innerHTML = `
            <div class="card-info">
                <h3>${escapeHtml(review.locationName)}</h3>
                <p><span class="label">Reviewer:</span> ${escapeHtml(review.username)}</p>
                <p><span class="label">Rating:</span> ${review.starRating} ★</p>
                <p class="review-comment">"${escapeHtml(review.reviewText || "")}"</p>
            </div>
            <div class="card-actions">
                <button class="danger-button" onclick="deleteReview(${review.reviewID})">Delete Review</button>
            </div>`;
        reviewListElement.appendChild(card);
    });
}

async function loadReviews() {
    const response = await fetch(`${API.reviews}?all=true`);
    const data = await readJson(response);
    reviews = Array.isArray(data.reviews) ? data.reviews : [];
    displayReviews();
}

const reviewSearch = document.getElementById("review-search");
if (reviewSearch) {
    reviewSearch.addEventListener("input", function () {
        const search = this.value.toLowerCase();
        displayReviews(reviews.filter((review) =>
            review.username.toLowerCase().includes(search)
            || review.locationName.toLowerCase().includes(search)
            || (review.reviewText || "").toLowerCase().includes(search)));
    });
}

async function deleteReview(reviewID) {
    if (!reviews.some((review) => review.reviewID === reviewID)
            || !confirm("Are you sure you want to delete this review?")) {
        return;
    }
    try {
        const response = await fetch(`${API.reviews}?reviewID=${reviewID}`, { method: "DELETE" });
        await readJson(response);
        reviews = reviews.filter((review) => review.reviewID !== reviewID);
        displayReviews();
        await loadLocations();
    } catch (error) {
        console.error(error);
        alert(error.message || "Unable to delete review.");
    }
}

async function initializeAdminDashboard() {
    const results = await Promise.allSettled([
        loadLocationRequests(),
        loadLocations(),
        loadReviews()
    ]);
    const failure = results.find((result) => result.status === "rejected");
    if (failure) {
        console.error(failure.reason);
        alert(failure.reason.message || "Some administrator data could not be loaded.");
    }
}

initializeAdminDashboard();
