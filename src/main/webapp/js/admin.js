//TEMPORARY location data, for testing code, delete later
let locationRequests = [
    {
        requestID: 1,
        name: "Trojan Grounds",
        address: "3607 Trousdale Pkwy",
        locationType: "Cafe",
        description: "Coffee shop and study location near campus."
    },
    {
        requestID: 2,
        name: "Sample Study Room",
        address: "USC Campus",
        locationType: "Study Spot",
        description: "Quiet indoor study area for students."
    }
];


let locations = [
    {
        locationID: 1,
        name: "Ministry of Coffee",
        address: "USC Village",
        locationType: "Cafe",
        averageRating: 4.5
    },
    {
        locationID: 2,
        name: "Leavey Library",
        address: "651 W 35th St",
        locationType: "Study Spot",
        averageRating: 4.3
    }
];


let reviews = [
    {
        reviewID: 1,
        userID: 1,
        username: "Natalie",
        locationID: 1,
        locationName: "Ministry of Coffee",
        starRating: 5,
        comment: "Great coffee and a nice place to study."
    },
    {
        reviewID: 2,
        userID: 2,
        username: "tommy",
        locationID: 2,
        locationName: "Leavey Library",
        starRating: 4,
        comment: "Usually quiet and has plenty of study space."
    }
];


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


// location requests ----------------------------------------

function displayLocationRequests() {

    const requestList = document.getElementById("request-list");
    const requestCount = document.getElementById("request-count");

    requestList.innerHTML = "";
    requestCount.textContent = `${locationRequests.length} Pending`;

    if (locationRequests.length === 0) {
        requestList.innerHTML ="<p>There are currently no pending location requests.</p>";
        return;
    }

    // Create a card for every request
    locationRequests.forEach((request) => {
        const card = document.createElement("div");
        card.className = "admin-card";
        card.innerHTML = `
		<div class="card-info">
            <h3>${request.name}</h3>
            <p>
                <span class="label">Address:</span>
                ${request.address}
            </p>
            <p>
                <span class="label">Description:</span>
                ${request.description}
            </p>
            <span class="tag">${request.locationType}</span>
        </div>

        <div class="card-actions">
            <button
                class="approve-button"
                onclick="approveRequest(${request.requestID})">
                Approve
            </button>

            <button
                class="danger-button"
                onclick="denyRequest(${request.requestID})">
                Deny
            </button>
        </div>
        `;
        requestList.appendChild(card);
    });
}


// approve location reqs ------------------------------

function approveRequest(requestID) {

    const request = locationRequests.find(request => request.requestID === requestID);
    if (!request) {
        return;
    }

    const confirmed = confirm(`Approve ${request.name} and add it to Trojan Spots?`);
    if (!confirmed) {
        return;
    }
	
    const newLocation = {

        locationID: Date.now(),
        name: request.name,
        address: request.address,
        locationType: request.locationType,
        averageRating: 0
    };

    locations.push(newLocation);

    locationRequests = locationRequests.filter(
        request => request.requestID !== requestID
    );

    displayLocationRequests();
    displayLocations();
    alert(`${request.name} was approved and added.`);


    /*
        BACKEND VERSION LATER:

        await fetch(
            `/locationRequests?requestID=${requestID}`,
            {
                method: "PUT",

                headers: {
                    "Content-Type": "application/json"
                },

                body: JSON.stringify({
                    action: "approve"
                })
            }
        );
    */
}

// deny location req ------------------------------------

function denyRequest(requestID) {

    const request = locationRequests.find(request => request.requestID === requestID);
    if (!request) {
        return;
    }

    const confirmed = confirm(`Are you sure you want to deny ${request.name}?`);
    if (!confirmed) {
        return;
    }

    locationRequests = locationRequests.filter(request => request.requestID !== requestID);
    displayLocationRequests();


    /*
        BACKEND VERSION LATER:

        await fetch(
            `/locationRequests?requestID=${requestID}`,
            {
                method: "DELETE"
            }
        );
    */
}


// locations ----------------------------------------------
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
                <h3>${location.name}</h3>
                <p>
                    <span class="label">Address:</span>
                    ${location.address}
                </p>
                <p>
                    <span class="label">Average Rating:</span>
                    ${location.averageRating} ★
                </p>
                <span class="tag">${location.locationType}</span>
            </div>

            <div class="card-actions">
                <button
                    class="edit-button"
                    onclick="openLocationModal(${location.locationID})">
                    Edit
                </button>

                <button
                    class="danger-button"
                    onclick="deleteLocation(${location.locationID})">
                    Delete
                </button>
            </div>
        `;

        locationListElement.appendChild(card);
    });
}

//location search ------------------------------------------------------

const locationSearch = document.getElementById("location-search");


if (locationSearch) {
    locationSearch.addEventListener("input", function () {

        const search = this.value.toLowerCase();
        const filteredLocations = locations.filter(
            (location) => {

                return (location.name.toLowerCase().includes(search)
                    ||location.locationType.toLowerCase().includes(search)
                    ||location.address.toLowerCase().includes(search));
            }
        );
        displayLocations(filteredLocations);
    });
}

// edit location window ----------------------------------------------

function openLocationModal(locationID) {
    const location = locations.find(location => location.locationID === locationID);
    if (!location) {
        return;
    }

    document.getElementById("edit-location-id").value = location.locationID;
    document.getElementById("edit-location-name").value = location.name;

    document.getElementById("edit-location-type").value = location.locationType;
    document.getElementById("edit-location-address").value = location.address;

    document.getElementById("edit-location-modal").classList.remove("hidden");
}


// close edit location menu
function closeLocationModal() {
    document.getElementById("edit-location-modal").classList.add("hidden");
}


// save edit location ---------------------------------------------

const editLocationForm = document.getElementById("edit-location-form");


if (editLocationForm) {
    editLocationForm.addEventListener("submit", function (event) {
            event.preventDefault();

            const locationID = Number(document.getElementById("edit-location-id").value);
            const location = locations.find(location => location.locationID === locationID);

            if (!location) {
                return;
            }

            location.name = document.getElementById("edit-location-name").value;
            location.locationType = document.getElementById("edit-location-type").value;
            location.address =document.getElementById("edit-location-address").value;

            displayLocations();
            closeLocationModal();

            /*
                BACKEND VERSION LATER:

                await fetch(
                    `/locations?locationID=${locationID}`,
                    {
                        method: "PUT",

                        headers: {
                            "Content-Type": "application/json"
                        },

                        body: JSON.stringify(location)
                    }
                );
            */
        }
    );
}


// delete location ------------------------------------------

function deleteLocation(locationID) {

    const location = locations.find(location => location.locationID === locationID);
    if (!location) {
        return;
    }

    const confirmed = confirm(`Are you sure you want to delete ${location.name}?`);
    if (!confirmed) {
        return;
    }

    locations = locations.filter(location => location.locationID !== locationID);
    displayLocations();

    /*
        BACKEND VERSION LATER:

        await fetch(
            `/locations?locationID=${locationID}`,
            {
                method: "DELETE"
            }
        );
    */
}

// reviews

function displayReviews(reviewList = reviews) {

    const reviewListElement =document.getElementById("review-list");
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
                <h3>${review.locationName}</h3>
                <p>
                    <span class="label">Reviewer:</span>
                    ${review.username}
                </p>

                <p>
                    <span class="label">Rating:</span>
                    ${review.starRating} ★
                </p>

                <p class="review-comment">
                    "${review.comment}"
                </p>
        	</div>
	        <div class="card-actions">
	
	            <button
	                class="danger-button"
	                onclick="deleteReview(${review.reviewID})">
	                Delete Review
	            </button>
	
	        </div>`;

        reviewListElement.appendChild(card);
    });
}


// search reviews -------------------------------------------------

const reviewSearch = document.getElementById("review-search");

if (reviewSearch) {
    reviewSearch.addEventListener("input", function () {
        const search = this.value.toLowerCase();
        const filteredReviews = reviews.filter(
            (review) => {
                return (review.username.toLowerCase().includes(search)
                    ||review.locationName.toLowerCase().includes(search)
                    ||review.comment.toLowerCase().includes(search)
                );
            }
        );
        displayReviews(filteredReviews);
    });
}


// delete review --------------------------------------------
function deleteReview(reviewID) {

    const review = reviews.find(review => review.reviewID === reviewID);
    if (!review) {
        return;
    }

    const confirmed = confirm("Are you sure you want to delete this review?");
    if (!confirmed) {
        return;
    }

    reviews = reviews.filter(review => review.reviewID !== reviewID);
    displayReviews();

    /*
        BACKEND VERSION LATER:

        await fetch(
            `/reviews?reviewID=${reviewID}`,
            {
                method: "DELETE"
            }
        );
    */
}

//init page load
displayLocationRequests();
displayLocations();
displayReviews();