const requestLocationButton = document.getElementById("requestLocationButton");
const locationRequestModal =document.getElementById("locationRequestModal");
const closeRequestModal = document.getElementById("closeRequestModal");
const cancelRequestButton = document.getElementById("cancelRequestButton");
const locationRequestForm = document.getElementById("locationRequestForm");
const requestMessage = document.getElementById("requestMessage");


requestLocationButton.addEventListener("click", () => {
    locationRequestModal.classList.remove("hidden");
});


closeRequestModal.addEventListener("click", () => {
    closeModal();
});


cancelRequestButton.addEventListener("click", () => {
    closeModal();
});


function closeModal() {
    locationRequestModal.classList.add("hidden");
    requestMessage.textContent = "";
}


locationRequestForm.addEventListener("submit", async (event) => {

        event.preventDefault();
        requestMessage.textContent = "";

        const locationRequest = {

            locationName: document.getElementById("requestLocationName").value.trim(),
            address: document.getElementById("requestAddress").value.trim(),
            city: document.getElementById("requestCity").value.trim(),
            state: document.getElementById("requestState").value.trim(),
            zipcode: document.getElementById("requestZipcode").value.trim(),
            locationTypes: [document.getElementById("requestLocationType").value],
            imageURL: document.getElementById("requestImageURL").value.trim()
        };


        try {
            const response =
                await fetch("locationRequests", {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body:
                        JSON.stringify(locationRequest)
                });


            const data = await response.json();

            if (!response.ok) {
                throw new Error(data.message);
            }

            alert("Your location request was submitted!");

            locationRequestForm.reset();
            document.getElementById("requestCity").value = "Los Angeles";
            document.getElementById("requestState").value = "CA";

            closeModal();

        } catch (error) {
            console.error(error);
            requestMessage.textContent = error.message || "Unable to submit location request.";
        }
    }
);