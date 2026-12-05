
// Navigation Tabs

const tabButtons = document.querySelectorAll(".tab-button");
const tabContents = document.querySelectorAll(".tab-content");

function showTab(selectedTab) {

    // Only the chosen tab and its section are active
    tabButtons.forEach(tab => {
        tab.classList.toggle("active", tab.dataset.tab === selectedTab);
    });

    tabContents.forEach(content => {
        content.classList.toggle("active", content.id === selectedTab);
    });
}

tabButtons.forEach(button => {
    button.addEventListener("click", function() {
        showTab(this.dataset.tab);
    });
});


// Talking to the server (the login cookie goes along automatically)

const LOGIN_PAGE = "login.html";
const MAP_PAGE = "map.html";

// Resolves with the JSON body, rejects with the server's error message.
// 401 means the login ran out, so the visitor goes to the login page; the promise then
// never settles, so no "couldn't save" message flashes up on the way out.
function api(method, url, body) {

    const options = {
        method: method,
        headers: { "Accept": "application/json" }
    };

    if (body !== undefined) {
        options.headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(body);
    }

    return fetch(url, options).then(response => {
        return response.json().catch(() => ({})).then(data => {
            if (response.status === 401) {
                window.location.href = LOGIN_PAGE;
                return new Promise(() => {});
            }
            if (!response.ok) {
                throw new Error(data.error || data.message || "Request failed (" + response.status + ")");
            }
            return data;
        });
    });
}

// Pictures and photos can be full web links or files in this app (assets/...)
function isImageUrl(url) {
    return /^https?:\/\//i.test(url || "") || (!!url && !/^[a-z][a-z0-9+.-]*:/i.test(url));
}

function isWebUrl(url) {
    return /^https?:\/\//i.test(url || "");
}


// Tag labels (GET api/tags): "Restaurant" shows as "Food", like on the map

const tagLabels = {};

function loadTagLabels() {

    return api("GET", "api/tags").then(data => {
        (data.categories || []).forEach(category => {
            category.tags.forEach(tag => {
                tagLabels[tag.value] = tag.label;
            });
        });
    }).catch(error => {
        console.error("Could not load tag names:", error); // the raw names show instead
    });
}

function tagLabel(value) {
    return tagLabels[value] || value;
}


// Logged-in User (GET api/me)

let user = null;

const USER_TYPE_LABELS = {
    Student: "USC Student",
    Professor: "USC Professor",
    Staff: "USC Staff",
    Alumni: "USC Alum",
    Other: "USC Community Member"
};

// The picture if there is one (falling back to the initial if it won't load), else the initial
function fillAvatar(avatar, initial) {

    avatar.textContent = initial;

    if (!isImageUrl(user.profilePictureURL)) {
        return;
    }

    const picture = document.createElement("img");
    picture.alt = "";
    picture.referrerPolicy = "no-referrer";
    picture.addEventListener("error", () => {
        avatar.textContent = initial;
    });
    picture.src = user.profilePictureURL;

    avatar.textContent = "";
    avatar.appendChild(picture);
}

function displayProfile() {

    // First name on the page (like the map's header), username in Account Settings
    const displayName = user.username || user.firstName;

    const initial = displayName.charAt(0).toUpperCase();

    document.getElementById("profileUsername").textContent =
        user.username;

    document.getElementById("navUsername").textContent =
        displayName;

    fillAvatar(document.getElementById("profileAvatar"), user.username.charAt(0).toUpperCase());

    fillAvatar(document.getElementById("navAvatar"), initial);

    document.getElementById("profileStatus").textContent =
        USER_TYPE_LABELS[user.userType] || "USC Community Member";

    document.getElementById("userMenuButton").setAttribute(
        "aria-label", "Account menu for " + displayName);

    document.getElementById("adminLink").hidden = !user.adminStatus;

    if (usernameInput.readOnly) {
        usernameInput.value = user.username;
    }

    if (pictureInput.readOnly) {
        pictureInput.value = user.profilePictureURL || "";
    }

    document.getElementById("emailInput").value =
        user.email;
}


// Favorites (GET and DELETE api/favorites)

let favorites = [];

function loadFavorites() {

    return api("GET", "api/favorites").then(data => {
        favorites = data.favorites;
        displayFavorites();
    });
}

// The location's photo with its credit, or a plain panel when it has none
function favoritePhoto(location) {

    const figure = document.createElement("figure");
    figure.className = "favorite-image";

    if (!isImageUrl(location.imageURL)) {
        figure.classList.add("no-photo");
        figure.textContent = "No photo yet";
        return figure;
    }

    const photo = document.createElement("img");
    photo.alt = "";
    photo.loading = "lazy";
    photo.referrerPolicy = "no-referrer";
    photo.src = location.imageURL;
    photo.addEventListener("error", () => {
        figure.textContent = "No photo yet";
        figure.classList.add("no-photo");
    });
    figure.appendChild(photo);

    const credit = photoCredit(location);
    if (credit) {
        figure.appendChild(credit);
    }

    return figure;
}

const LICENSE_PATTERN = /\bCC (BY(?:-(?:SA|NC|ND))*) (\d\.\d)\b/;

// "Ken Lund, CC BY-SA 2.0" -> "Photo: Ken Lund, CC BY-SA 2.0", with the name linking to where
// the photo came from and the license to its summary (Creative Commons photos require this)
function photoCredit(location) {

    const credit = location.imageCredit;

    if (!credit) {
        return null;
    }

    const caption = document.createElement("figcaption");
    caption.className = "photo-credit";
    caption.append("Photo: ");

    const license = LICENSE_PATTERN.exec(credit);
    const who = license
        ? credit.slice(0, license.index).replace(/[\s,]+$/, "")
        : credit;

    if (isWebUrl(location.imageSourceURL)) {
        caption.append(externalLink(location.imageSourceURL, who || "Source"));
    } else {
        caption.append(who);
    }

    if (license) {
        const licenseUrl = "https://creativecommons.org/licenses/"
            + license[1].toLowerCase() + "/" + license[2] + "/";
        caption.append((who || isWebUrl(location.imageSourceURL)) ? ", " : "");
        caption.append(externalLink(licenseUrl, license[0]));
        caption.append(credit.slice(license.index + license[0].length));
    }

    return caption;
}

function externalLink(url, text) {
    const link = document.createElement("a");
    link.href = url;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    link.textContent = text;
    return link;
}

function ratingText(location) {

    if (!location.reviewCount) {
        return "No reviews yet";
    }

    return location.averageRating.toFixed(1) + " ⭐ · "
        + location.reviewCount + (location.reviewCount === 1 ? " review" : " reviews");
}

function displayFavorites() {

    const favoritesList =
        document.getElementById("favoritesList");

    document.getElementById("favoriteCount").textContent =
        favorites.length;

    favoritesList.innerHTML = "";

    if (favorites.length === 0) {
        favoritesList.textContent =
            "You have not saved any locations yet. Tap the bookmark on a spot in Explore to save it here.";
        return;
    }

    favorites.forEach(favorite => {

        const card = document.createElement("div");

        card.className = "favorite-card";

        // Names and tags come from the database, so they're set as text, not HTML
        card.innerHTML = `
            <div class="favorite-info">
                <h3><a></a></h3>

                <p class="rating"></p>

                <div class="tags"></div>
            </div>

            <button type="button" class="favorite-button">
                ★
            </button>
        `;

        card.prepend(favoritePhoto(favorite));

        const link = card.querySelector("h3 a");
        link.href = MAP_PAGE + "?location=" + favorite.locationID;
        link.textContent = favorite.locationName;

        card.querySelector(".rating").textContent = ratingText(favorite);

        const tags = card.querySelector(".tags");

        (favorite.locationTypes || []).forEach(type => {
            tags.appendChild(makeTag(tagLabel(type), "tag"));
        });

        (favorite.features || []).forEach(feature => {
            tags.appendChild(makeTag(tagLabel(feature), "tag feature-tag"));
        });

        const removeButton = card.querySelector(".favorite-button");
        removeButton.title = "Remove from favorites";
        removeButton.setAttribute("aria-label", "Remove " + favorite.locationName + " from favorites");
        removeButton.addEventListener("click", () => removeFavorite(favorite));

        favoritesList.appendChild(card);
    });
}

function makeTag(text, className) {
    const tag = document.createElement("span");
    tag.className = className;
    tag.textContent = text;
    return tag;
}

function removeFavorite(favorite) {

    if (confirm("Remove " + favorite.locationName + " from your favorites?")) {

        api("DELETE", "api/favorites?locationID=" + encodeURIComponent(favorite.locationID))
            .then(loadFavorites)
            .catch(error => alert("Couldn't remove this favorite: " + error.message));
    }
}


// My Reviews (GET api/reviews?mine=true, PUT and DELETE api/reviews?reviewID=...)

let reviews = [];

function loadReviews() {

    return api("GET", "api/reviews?mine=true").then(data => {
        reviews = data.reviews; // kept whole, so the edit form gets what it needs
        displayReviews();
    });
}

function displayReviews() {

    const reviewsList =
        document.getElementById("reviewsList");

    document.getElementById("reviewCount").textContent =
        reviews.length;

    reviewsList.innerHTML = "";

    if (reviews.length === 0) {
        reviewsList.textContent =
            "You have not submitted any reviews yet.";
        return;
    }

    reviews.forEach(review => {

        const card = document.createElement("div");

        card.className = "review-card";

        card.innerHTML = `
            <div class="review-header">

                <h3><a></a></h3>

                <div class="review-actions">
                    <button type="button" class="edit-button">
                        Edit
                    </button>

                    <button type="button" class="delete-button">
                        Delete
                    </button>
                </div>

            </div>

            <div class="review-stars"></div>

            <p class="review-comment"></p>
        `;

        const link = card.querySelector("h3 a");
        link.href = MAP_PAGE + "?location=" + review.locationID;
        link.textContent = review.locationName;

        const stars = card.querySelector(".review-stars");
        stars.textContent = "★".repeat(review.starRating) + "☆".repeat(5 - review.starRating);
        stars.setAttribute("aria-label", review.starRating + " out of 5 stars");

        card.querySelector(".review-comment").textContent =
            review.reviewText || "";

        const editButton = card.querySelector(".edit-button");
        editButton.setAttribute("aria-label", "Edit your review of " + review.locationName);
        editButton.addEventListener("click", () => editReview(review));

        const deleteButton = card.querySelector(".delete-button");
        deleteButton.setAttribute("aria-label", "Delete your review of " + review.locationName);
        deleteButton.addEventListener("click", () => deleteReview(review));

        reviewsList.appendChild(card);
    });
}

// The same review form as the map and the All Reviews page (js/reviews.js)
function editReview(review) {

    TrojanReviews.openForm({
        review: review,
        locationName: review.locationName,
        onSaved: () => {
            loadReviews().catch(error =>
                showLoadError("reviewsList", "Your reviews couldn't be loaded right now.", error));
            // the location's average changed, and favorites show it
            loadFavorites().catch(error => console.error("Could not refresh favorites:", error));
        }
    });
}

function deleteReview(review) {

    if (confirm("Delete your review of " + review.locationName + "? This cannot be undone.")) {

        api("DELETE", "api/reviews?reviewID=" + encodeURIComponent(review.reviewID))
            .then(() => {
                loadFavorites().catch(error => console.error("Could not refresh favorites:", error));
                return loadReviews();
            })
            .catch(error => alert("Couldn't delete your review: " + error.message));
    }
}


// My Location Requests (GET locationRequests?mine=true)

let requests = [];

const REQUEST_STATUS = {
    Pending: { text: "Waiting for review", className: "status-pending" },
    Approved: { text: "Approved: now on the map", className: "status-approved" },
    Rejected: { text: "Not approved", className: "status-rejected" }
};

function loadRequests() {

    return api("GET", "locationRequests?mine=true").then(data => {
        requests = data.requests;
        displayRequests();
    });
}

function displayRequests() {

    const requestsList =
        document.getElementById("requestsList");

    document.getElementById("requestCount").textContent =
        requests.length;

    requestsList.innerHTML = "";

    if (requests.length === 0) {
        requestsList.textContent =
            "You have not requested any locations yet. Use + Add Location at the top to suggest one.";
        return;
    }

    requests.forEach(request => {

        const card = document.createElement("div");

        card.className = "request-card";

        card.innerHTML = `
            <div class="request-header">
                <h3></h3>
                <span class="request-status"></span>
            </div>

            <p class="request-address"></p>

            <div class="tags"></div>

            <p class="request-date"></p>
        `;

        card.querySelector("h3").textContent = request.locationName;

        const status = REQUEST_STATUS[request.reviewStatus]
            || { text: request.reviewStatus, className: "status-pending" };
        const badge = card.querySelector(".request-status");
        badge.textContent = status.text;
        badge.classList.add(status.className);

        card.querySelector(".request-address").textContent =
            [request.address, request.city, request.state + " " + request.zipcode].join(", ");

        (request.locationTypes || []).forEach(type => {
            card.querySelector(".tags").appendChild(makeTag(tagLabel(type), "tag"));
        });

        card.querySelector(".request-date").textContent = request.createdTime
            ? "Requested " + new Date(request.createdTime).toLocaleDateString(undefined,
                { year: "numeric", month: "short", day: "numeric" })
            : "";

        requestsList.appendChild(card);
    });
}

// The + Add Location pop-up (js/locationRequests.js) says when a request went through
document.addEventListener("locationrequest:submitted", () => {
    loadRequests().catch(error =>
        showLoadError("requestsList", "Your requests couldn't be loaded right now.", error));
});


// Account Settings messages

const settingsMessage =
    document.getElementById("settingsMessage");

// kind: "error" (red), "success" (green) or nothing (plain)
function showSettingsMessage(text, kind) {
    settingsMessage.textContent = text;
    settingsMessage.classList.toggle("is-error", kind === "error");
    settingsMessage.classList.toggle("is-success", kind === "success");
}


// Edit Username and Picture (PUT api/profile)

const usernameInput =
    document.getElementById("usernameInput");

const editUsernameButton =
    document.getElementById("editUsernameButton");

const cancelUsernameButton =
    document.getElementById("cancelUsernameButton");

const pictureInput =
    document.getElementById("pictureInput");

const editPictureButton =
    document.getElementById("editPictureButton");

const cancelPictureButton =
    document.getElementById("cancelPictureButton");

// A row with Edit/Save and Cancel. save(value) returns a promise; the row stays open if it fails.
function makeEditableRow(input, editButton, cancelButton, currentValue, save) {

    function setEditing(editing) {
        input.readOnly = !editing;
        editButton.textContent = editing ? "Save" : "Edit";
        cancelButton.hidden = !editing;
        if (editing) {
            input.focus();
            input.select();
        }
    }

    function cancel() {
        input.value = currentValue();
        setEditing(false);
        showSettingsMessage("");
        editButton.focus();
    }

    function submit() {
        editButton.disabled = true;
        save(input.value.trim()).then(saved => {
            if (saved) {
                setEditing(false);
                input.value = currentValue();
            }
        }).finally(() => {
            editButton.disabled = false;
        });
    }

    editButton.addEventListener("click", () => {
        if (!user) {
            return; // still loading
        }
        if (input.readOnly) {
            showSettingsMessage("");
            setEditing(true);
        } else {
            submit();
        }
    });

    cancelButton.addEventListener("click", cancel);

    input.addEventListener("keydown", event => {
        if (input.readOnly) {
            return;
        }
        if (event.key === "Enter") {
            event.preventDefault();
            submit();
        } else if (event.key === "Escape") {
            cancel();
        }
    });
}

// Sends the change; resolves true when saved, false (with a message shown) when not
function saveProfile(changes, successText) {

    return api("PUT", "api/profile", changes).then(data => {
        user = data.user;
        displayProfile();
        showSettingsMessage(successText, "success");
        return true;
    }).catch(error => {
        showSettingsMessage(error.message, "error");
        return false;
    });
}

makeEditableRow(usernameInput, editUsernameButton, cancelUsernameButton,
    () => user.username,
    newUsername => {

        if (newUsername === "") {
            showSettingsMessage("Username cannot be empty.", "error");
            return Promise.resolve(false);
        }

        if (newUsername === user.username) {
            showSettingsMessage("");
            return Promise.resolve(true);
        }

        return saveProfile({ username: newUsername }, "Username saved.");
    });

makeEditableRow(pictureInput, editPictureButton, cancelPictureButton,
    () => user.profilePictureURL || "",
    newPicture => {

        if (newPicture === (user.profilePictureURL || "")) {
            showSettingsMessage("");
            return Promise.resolve(true);
        }

        if (newPicture === "") {
            return saveProfile({ profilePictureURL: null }, "Picture removed. Your initial shows instead.");
        }

        if (!isWebUrl(newPicture)) {
            showSettingsMessage("Please enter a full web link to a picture, starting with https://", "error");
            return Promise.resolve(false);
        }

        // Check the link really is a picture before saving it
        showSettingsMessage("Checking the picture...");
        return checkImage(newPicture).then(loads => {
            if (!loads) {
                showSettingsMessage("That link didn't open as a picture. Use a direct link to an image file "
                    + "(right-click the picture and choose Copy Image Address).", "error");
                return false;
            }
            return saveProfile({ profilePictureURL: newPicture }, "Picture saved.");
        });
    });

// Resolves true if the browser can show the image within 10 seconds
function checkImage(url) {

    return new Promise(resolve => {
        const probe = new Image();
        const timer = setTimeout(() => resolve(false), 10000);
        probe.referrerPolicy = "no-referrer";
        probe.onload = () => {
            clearTimeout(timer);
            resolve(probe.naturalWidth > 0);
        };
        probe.onerror = () => {
            clearTimeout(timer);
            resolve(false);
        };
        probe.src = url;
    });
}


// Change Password (PUT api/profile/password)

const editPasswordButton =
    document.getElementById("editPasswordButton");

const passwordForm =
    document.getElementById("passwordForm");

function showPasswordForm(show) {
    passwordForm.hidden = !show;
    editPasswordButton.setAttribute("aria-expanded", show ? "true" : "false");
    passwordForm.reset();
    if (show) {
        document.getElementById("currentPassword").focus();
    }
}

editPasswordButton.addEventListener("click", () => {
    showSettingsMessage("");
    showPasswordForm(passwordForm.hidden);
});

document.getElementById("cancelPasswordButton").addEventListener("click", () => {
    showSettingsMessage("");
    showPasswordForm(false);
    editPasswordButton.focus();
});

passwordForm.addEventListener("submit", event => {

    event.preventDefault();

    const currentPassword = document.getElementById("currentPassword").value;
    const newPassword = document.getElementById("newPassword").value;
    const confirmPassword = document.getElementById("confirmPassword").value;

    if (newPassword !== confirmPassword) {
        showSettingsMessage("The new passwords don't match.", "error");
        document.getElementById("confirmPassword").focus();
        return;
    }

    const saveButton = document.getElementById("savePasswordButton");
    saveButton.disabled = true;

    api("PUT", "api/profile/password", { currentPassword: currentPassword, newPassword: newPassword })
        .then(() => {
            showPasswordForm(false);
            showSettingsMessage("Password changed.", "success");
            editPasswordButton.focus();
        })
        .catch(error => showSettingsMessage(error.message, "error"))
        .finally(() => {
            saveButton.disabled = false;
        });
});


// Header menu: Account Settings and Log Out (js/userMenu.js)

TrojanUserMenu.attach(
    document.getElementById("userMenuButton"),
    document.getElementById("userMenu"),
    { onLoggedOut: () => window.location.href = MAP_PAGE });

document.getElementById("settingsMenuItem").addEventListener("click", () => {
    showTab("settings");
    document.getElementById("settings").scrollIntoView({ behavior: "smooth", block: "start" });
});


// Initialize Profile Page: visitors who aren't logged in go to the login page

function showLoadError(listId, message, error) {
    console.error(message, error);
    document.getElementById(listId).textContent = message;
}

api("GET", "api/me").then(data => {

    if (!data.loggedIn) {
        window.location.href = LOGIN_PAGE;
        return;
    }

    user = data.user;
    displayProfile();

    // Tag names first, so the cards show "Food" rather than "Restaurant" from the start
    loadTagLabels().then(() => {

        loadFavorites().catch(error =>
            showLoadError("favoritesList", "Your favorites couldn't be loaded right now.", error));

        loadRequests().catch(error =>
            showLoadError("requestsList", "Your requests couldn't be loaded right now.", error));
    });

    loadReviews().catch(error =>
        showLoadError("reviewsList", "Your reviews couldn't be loaded right now.", error));

}).catch(error => {
    console.error("Could not load your profile:", error);
    document.getElementById("profileUsername").textContent = "Couldn't load your profile";
});
