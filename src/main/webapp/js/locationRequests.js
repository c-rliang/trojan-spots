// The "+ Add Location" popup, used on the map page and the profile page.
// A logged-in user suggests a spot and pins it on a small map; an admin approves or
// denies it on the Admin Dashboard (approving puts it on the map at that pin).
// After a request is sent the page gets a "locationrequest:submitted" event
// (the profile page uses it to refresh My Requests).
// Needs Leaflet (L) loaded before this file.
(function () {
    "use strict";

    const LOGIN_PAGE = "login.html";
    const USC_CENTER = [34.0224, -118.2851];
    const START_ZOOM = 16;

    const requestLocationButton = document.getElementById("requestLocationButton");
    const locationRequestModal = document.getElementById("locationRequestModal");
    const closeRequestModal = document.getElementById("closeRequestModal");
    const cancelRequestButton = document.getElementById("cancelRequestButton");
    const locationRequestForm = document.getElementById("locationRequestForm");
    const requestMessage = document.getElementById("requestMessage");
    const submitButton = locationRequestForm.querySelector("[type=submit]");
    const requestCoordinates = document.getElementById("requestCoordinates");

    let pinMap = null; // made the first time the popup opens (Leaflet needs to see the map's size)
    let pin = null;    // the user's marker, once they click the map


    requestLocationButton.addEventListener("click", openModal);
    closeRequestModal.addEventListener("click", closeModal);
    cancelRequestButton.addEventListener("click", closeModal);

    // Clicking the dark area around the form, or pressing Escape, also closes it
    locationRequestModal.addEventListener("click", (event) => {
        if (event.target === locationRequestModal) {
            closeModal();
        }
    });

    document.addEventListener("keydown", (event) => {
        if (event.key === "Escape" && isOpen()) {
            closeModal();
        }
    });


    function isOpen() {
        return !locationRequestModal.classList.contains("hidden");
    }

    // Only logged-in users can suggest a spot, so anyone else goes to the login page first
    async function openModal() {
        try {
            const response = await fetch("api/me", { cache: "no-store" });
            const me = await response.json();
            if (!me.loggedIn) {
                window.location.href = LOGIN_PAGE;
                return;
            }
        } catch (error) {
            // If that check fails, open the form anyway: sending it says if they need to log in
            console.error(error);
        }

        requestMessage.textContent = "";
        locationRequestModal.classList.remove("hidden");
        showPinMap();
        document.getElementById("requestLocationName").focus();
    }

    function closeModal() {
        locationRequestModal.classList.add("hidden");
        requestMessage.textContent = "";
        requestLocationButton.focus();
    }


    // ---------- the map pin ----------

    function showPinMap() {
        if (typeof L === "undefined") {
            requestCoordinates.textContent = "The map couldn't load. Check your internet connection and refresh the page.";
            return;
        }
        if (!pinMap) {
            pinMap = L.map("requestMap", { center: USC_CENTER, zoom: START_ZOOM });
            L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
                maxZoom: 19,
                attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            }).addTo(pinMap);
            pinMap.on("click", (event) => placePin(event.latlng));
        }
        pinMap.invalidateSize(); // the popup was hidden, so the map re-measures itself
    }

    function placePin(point) {
        if (pin) {
            pin.setLatLng(point);
        } else {
            pin = L.marker(point, { draggable: true, title: "Your pin (drag to move)" }).addTo(pinMap);
            pin.on("dragend", describePin);
        }
        describePin();
        requestMessage.textContent = "";
    }

    function describePin() {
        if (!pin) {
            requestCoordinates.textContent = "No pin placed yet.";
            return;
        }
        const point = pin.getLatLng();
        requestCoordinates.textContent = `Pin at ${point.lat.toFixed(6)}, ${point.lng.toFixed(6)}`;
    }

    // After a request is sent: no pin, and the map back over campus
    function clearPin() {
        if (pin) {
            pin.remove();
            pin = null;
        }
        if (pinMap) {
            pinMap.setView(USC_CENTER, START_ZOOM);
        }
        describePin();
    }


    locationRequestForm.addEventListener("submit", async (event) => {

        event.preventDefault();
        requestMessage.textContent = "";

        if (!pin) {
            requestMessage.textContent = "Click the map to place a pin where the spot is.";
            return;
        }
        const point = pin.getLatLng();

        const locationRequest = {
            locationName: document.getElementById("requestLocationName").value.trim(),
            address: document.getElementById("requestAddress").value.trim(),
            city: document.getElementById("requestCity").value.trim(),
            state: document.getElementById("requestState").value.trim(),
            zipcode: document.getElementById("requestZipcode").value.trim(),
            locationTypes: [document.getElementById("requestLocationType").value],
            // optional: empty when the user has no photo
            imageURL: document.getElementById("requestImageURL").value.trim(),
            // rounded to what the database keeps (6 decimal places, about 10 cm)
            latitude: Number(point.lat.toFixed(6)),
            longitude: Number(point.lng.toFixed(6))
        };

        submitButton.disabled = true; // no double submissions while this one is sending

        try {
            const response =
                await fetch("locationRequests", {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(locationRequest)
                });

            // An error page from the server (not JSON) still gets a readable message
            const data = await response.json().catch(() => ({}));

            if (response.status === 401) {
                throw new Error("You've been logged out. Please log in again to send a request.");
            }
            if (!response.ok) {
                throw new Error(data.message || data.error
                    || "Unable to submit location request (error " + response.status + ").");
            }

            document.dispatchEvent(new CustomEvent("locationrequest:submitted", { detail: data }));

            alert("Your location request was submitted! An admin will review it soon.");

            locationRequestForm.reset(); // City and State go back to Los Angeles, CA
            clearPin();
            closeModal();

        } catch (error) {
            console.error(error);
            requestMessage.textContent = error.message || "Unable to submit location request.";
        } finally {
            submitButton.disabled = false;
        }
    });
})();
