// Login and registration share this script and css/login.css.
(function () {
    "use strict";

    var form = document.querySelector(".auth-form");
    var registering = form.id === "registerForm";
    var message = document.getElementById("formMessage");
    var submitButton = form.querySelector('button[type="submit"]');
    var passwordInput = document.getElementById("password");
    var uscEmail = /^[A-Za-z0-9!#$%&'*+/=?^_\x60{|}~-]+(?:\.[A-Za-z0-9!#$%&'*+/=?^_\x60{|}~-]+)*@usc\.edu$/i;

    function showMessage(text, success) {
        message.textContent = text;
        message.classList.toggle("success", !!success);
    }

    // The Verify Email page, with the email filled in. justSent: a code was emailed a moment ago.
    function goToVerify(email, justSent) {
        window.location.href = "verify.html?email=" + encodeURIComponent(email) + (justSent ? "&sent=1" : "");
    }

    function invalid(text, input) {
        showMessage(text, false);
        input.focus();
        return false;
    }

    function validateRegistration(data) {
        if (!data.firstName) {
            return invalid("Please enter your first name.", form.elements.firstName);
        }
        if (!data.lastName) {
            return invalid("Please enter your last name.", form.elements.lastName);
        }
        if (data.firstName.length > 50 || data.lastName.length > 50) {
            return invalid("First and last names can each be at most 50 characters long.", form.elements.firstName);
        }
        if (data.username.length < 3 || data.username.length > 30) {
            return invalid("Usernames must be 3 to 30 characters long.", form.elements.username);
        }
        if (!/^[A-Za-z0-9_.-]+$/.test(data.username)) {
            return invalid("Usernames can only use letters, numbers, periods (.), dashes (-) and underscores (_).",
                form.elements.username);
        }
        if (data.email.length > 100 || !uscEmail.test(data.email)) {
            return invalid("Please enter a valid USC email address ending in @usc.edu.", form.elements.email);
        }
        if (data.password.length < 8 || data.password.length > 128) {
            return invalid("Passwords must be 8 to 128 characters long.", passwordInput);
        }
        if (!/\p{L}/u.test(data.password) || !/\d/.test(data.password)) {
            return invalid("Passwords need at least one letter and one number.", passwordInput);
        }
        if (data.password !== data.confirmPassword) {
            return invalid("The passwords don't match.", form.elements.confirmPassword);
        }
        return true;
    }

    document.querySelectorAll(".password-toggle").forEach(function (button) {
        var input = document.getElementById(button.dataset.password);
        var label = button.getAttribute("aria-label");
        button.addEventListener("click", function () {
            var visible = input.type === "password";
            input.type = visible ? "text" : "password";
            button.setAttribute("aria-pressed", visible ? "true" : "false");
            button.setAttribute("aria-label", visible ? label.replace("Show", "Hide") : label);
        });
    });

    form.addEventListener("submit", function (event) {
        event.preventDefault();
        if (submitButton.disabled) {
            return;
        }
        showMessage("", false);
        var data = { password: passwordInput.value };
        if (registering) {
            data.firstName = form.elements.firstName.value.trim();
            data.lastName = form.elements.lastName.value.trim();
            data.username = form.elements.username.value.trim();
            data.email = form.elements.email.value.trim().toLowerCase();
            data.confirmPassword = form.elements.confirmPassword.value;
            data.userType = form.elements.userType.value;
            if (!validateRegistration(data)) {
                return;
            }
        } else {
            data.identifier = form.elements.identifier.value.trim();
            if (!data.identifier) {
                invalid("Please enter your username or USC email.", form.elements.identifier);
                return;
            }
            if (!data.password) {
                invalid("Please enter your password.", passwordInput);
                return;
            }
        }

        var label = submitButton.textContent;
        submitButton.disabled = true;
        submitButton.textContent = registering ? "Creating account..." : "Logging in...";

        fetch(registering ? "api/register" : "api/login", {
            method: "POST",
            credentials: "same-origin",
            headers: { "Accept": "application/json", "Content-Type": "application/json" },
            body: JSON.stringify(data)
        }).then(function (response) {
            return response.json().catch(function () { return {}; }).then(function (body) {
                if (body.needsVerification && body.email) {
                    // Right password, email not verified yet: go enter the code (LoginServlet sent one)
                    goToVerify(body.email);
                    return new Promise(function () {});
                }
                if (!response.ok) {
                    throw new Error(body.error || "Request failed (" + response.status + "). Please try again.");
                }
                return body;
            });
        }).then(function (body) {
            if (registering) {
                if (body.registered !== true) {
                    throw new Error("The server returned an unexpected response. Please try again.");
                }
                // The account has to be verified with the emailed code before it can log in
                showMessage("Account created! Check your USC email for a 6-digit code...", true);
                goToVerify(data.email, true);
                return new Promise(function () {});
            } else {
                if (!body.user) {
                    throw new Error("The server returned an unexpected response. Please try again.");
                }
                window.location.href = "map.html";
            }
        }).catch(function (error) {
            showMessage(error.message === "Failed to fetch"
                ? "Could not reach the server. Please try again." : error.message, false);
        }).finally(function () {
            submitButton.disabled = false;
            submitButton.textContent = label;
        });
    });
})();
