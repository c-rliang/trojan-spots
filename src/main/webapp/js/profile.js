
// Navigation Tabs

const tabButtons = document.querySelectorAll(".tab-button");
const tabContents = document.querySelectorAll(".tab-content");

tabButtons.forEach(button => {
    button.addEventListener("click", function() {

        // Remove active class from all tabs
        tabButtons.forEach(tab => {
            tab.classList.remove("active");
        });

        tabContents.forEach(content => {
            content.classList.remove("active");
        });

        // Activate selected tab
        this.classList.add("active");

        const selectedTab = this.dataset.tab;

        document.getElementById(selectedTab)
            .classList.add("active");
    });
});


// Temporary User Information

const user = {
    username: "Evelyn",
    email: "example@usc.edu",
    userType: "Student"
};

function displayProfile() {

    const initial = user.username.charAt(0).toUpperCase();

    document.getElementById("profileUsername").textContent =
        user.username;

    document.getElementById("navUsername").textContent =
        user.username;

    document.getElementById("profileAvatar").textContent =
        initial;

    document.getElementById("navAvatar").textContent =
        initial;

    document.getElementById("profileStatus").textContent =
        "USC " + user.userType;

    document.getElementById("usernameInput").value =
        user.username;

    document.getElementById("emailInput").value =
        user.email;
}


// Temporary Favorites Data

let favorites = [
    {
        id: 1,
        name: "Ministry of Coffee",
        rating: 4.5,
        type: "Cafe"
    },
    {
        id: 2,
        name: "Leavey Library",
        rating: 4.8,
        type: "Study Spot"
    },
    {
        id: 3,
        name: "Tutor Campus Center",
        rating: 4.2,
        type: "Restaurant"
    }
];

function displayFavorites() {

    const favoritesList =
        document.getElementById("favoritesList");

    document.getElementById("favoriteCount").textContent =
        favorites.length;

    favoritesList.innerHTML = "";

    if (favorites.length === 0) {
        favoritesList.textContent =
            "You have not saved any locations yet.";
        return;
    }

    favorites.forEach(favorite => {

        const card = document.createElement("div");

        card.className = "favorite-card";

        card.innerHTML = `
            <div class="favorite-info">
                <h3>${favorite.name}</h3>

                <p class="rating">
                    ${favorite.rating} ⭐
                </p>

                <div class="tags">
                    <span class="tag">${favorite.type}</span>
                </div>
            </div>

            <button class="favorite-button"
                    onclick="removeFavorite(${favorite.id})"
                    aria-label="Remove favorite">
                ★
            </button>
        `;

        favoritesList.appendChild(card);
    });
}

function removeFavorite(id) {

    if (confirm("Remove this location from your favorites?")) {

        favorites = favorites.filter(favorite => {
            return favorite.id !== id;
        });

        displayFavorites();
    }
}


// Temporary Reviews Data

let reviews = [
    {
        id: 1,
        location: "Ministry of Coffee",
        rating: 5,
        comment: "Great coffee and a nice place to study."
    },
    {
        id: 2,
        location: "Leavey Library",
        rating: 4,
        comment: "Good study space, but it gets crowded."
    }
];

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

                <h3></h3>

                <div class="review-actions">
                    <button class="edit-button"
                            onclick="editReview(${review.id})">
                        Edit
                    </button>

                    <button class="delete-button"
                            onclick="deleteReview(${review.id})">
                        Delete
                    </button>
                </div>

            </div>

            <div class="review-stars">
                ${"★".repeat(review.rating)}
                ${"☆".repeat(5 - review.rating)}
            </div>

            <p class="review-comment"></p>
        `;

        card.querySelector("h3").textContent =
            review.location;

        card.querySelector(".review-comment").textContent =
            review.comment;

        reviewsList.appendChild(card);
    });
}

function editReview(id) {

    const review = reviews.find(review => {
        return review.id === id;
    });

    if (!review) {
        return;
    }

    const newComment = prompt(
        "Edit your review:",
        review.comment
    );

    if (newComment === null) {
        return;
    }

    const newRating = prompt(
        "Enter a rating from 1 to 5:",
        review.rating
    );

    if (newRating === null) {
        return;
    }

    const rating = Number(newRating);

    if (!Number.isInteger(rating) ||
        rating < 1 || rating > 5) {

        alert("Please enter a valid rating from 1 to 5.");
        return;
    }

    review.comment = newComment;
    review.rating = rating;

    displayReviews();
}

function deleteReview(id) {

    if (confirm("Are you sure you want to delete this review?")) {

        reviews = reviews.filter(review => {
            return review.id !== id;
        });

        displayReviews();
    }
}


// Edit Username

const usernameInput =
    document.getElementById("usernameInput");

const editUsernameButton =
    document.getElementById("editUsernameButton");

const settingsMessage =
    document.getElementById("settingsMessage");

editUsernameButton.addEventListener("click", function() {

    if (usernameInput.readOnly) {

        usernameInput.readOnly = false;
        usernameInput.focus();

        this.textContent = "Save";

    } else {

        const newUsername = usernameInput.value.trim();

        if (newUsername === "") {

            settingsMessage.textContent =
                "Username cannot be empty.";

            settingsMessage.style.color = "#990000";

            return;
        }

        user.username = newUsername;

        usernameInput.readOnly = true;

        this.textContent = "Edit";

        displayProfile();

        settingsMessage.textContent =
            "Username updated in preview.";

        settingsMessage.style.color = "green";
    }
});


// Password Editing Placeholder

document.getElementById("editPasswordButton")
    .addEventListener("click", function() {

        alert("Password changes will be available once the backend is connected.");
    });


// Initialize Profile Page

displayProfile();
displayFavorites();
displayReviews();
