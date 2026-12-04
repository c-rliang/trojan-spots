/*
 * Verify Email page (verify.html): type the 6-digit code from the email.
 *
 *   POST api/verify-email         {email, code}  -> logged in, then on to the map
 *   POST api/verify-email/resend  {email}        -> a new code is emailed (at most once a minute)
 *
 * verify.html?email=tommy@usc.edu fills in the email; sign-up and login send people here that way.
 */
(function () {
    "use strict";

    var form = document.getElementById("verifyForm");
    var emailInput = document.getElementById("email");
    var codeInput = document.getElementById("code");
    var message = document.getElementById("formMessage");
    var submitButton = form.querySelector('button[type="submit"]');
    var resendButton = document.getElementById("resendButton");
    var intro = document.getElementById("verifyIntro");
    var uscEmail = /^[^\s@]+@usc\.edu$/i;
    var RESEND_WAIT = 60; // seconds; matches VerificationDAO.RESEND_SECONDS

    function showMessage(text, success) {
        message.textContent = text;
        message.classList.toggle("success", !!success);
    }

    function post(url, body) {
        return fetch(url, {
            method: "POST",
            credentials: "same-origin",
            headers: { "Accept": "application/json", "Content-Type": "application/json" },
            body: JSON.stringify(body)
        }).then(function (response) {
            return response.json().catch(function () { return {}; }).then(function (data) {
                if (!response.ok) {
                    throw new Error(data.error || "Request failed (" + response.status + "). Please try again.");
                }
                return data;
            });
        }, function () {
            throw new Error("Could not reach the server. Please try again.");
        });
    }

    // "Send me a new code" waits a minute between sends, with a countdown on the button
    var countdownTimer = null;
    function startCountdown(seconds) {
        clearInterval(countdownTimer);
        var left = seconds;
        resendButton.disabled = true;
        resendButton.textContent = "Send me a new code (" + left + "s)";
        countdownTimer = setInterval(function () {
            left -= 1;
            if (left <= 0) {
                clearInterval(countdownTimer);
                resendButton.disabled = false;
                resendButton.textContent = "Send me a new code";
            } else {
                resendButton.textContent = "Send me a new code (" + left + "s)";
            }
        }, 1000);
    }

    // Only digits, at most 6 (pasting "123 456" works too)
    codeInput.addEventListener("input", function () {
        var digits = codeInput.value.replace(/\D/g, "").slice(0, 6);
        if (codeInput.value !== digits) {
            codeInput.value = digits;
        }
    });

    form.addEventListener("submit", function (event) {
        event.preventDefault();
        if (submitButton.disabled) {
            return;
        }
        var email = emailInput.value.trim().toLowerCase();
        var code = codeInput.value.replace(/\D/g, "");
        if (!uscEmail.test(email)) {
            showMessage("Please enter your USC email address.", false);
            emailInput.focus();
            return;
        }
        if (code.length !== 6) {
            showMessage("Please enter the 6-digit code from the email.", false);
            codeInput.focus();
            return;
        }
        submitButton.disabled = true;
        submitButton.textContent = "Verifying...";
        showMessage("", false);
        post("api/verify-email", { email: email, code: code })
            .then(function () {
                showMessage("Email verified! Taking you to Trojan Spots...", true);
                setTimeout(function () { window.location.href = "map.html"; }, 900);
            })
            .catch(function (error) {
                submitButton.disabled = false;
                submitButton.textContent = "Verify";
                showMessage(error.message, false);
                codeInput.select();
            });
    });

    resendButton.addEventListener("click", function () {
        var email = emailInput.value.trim().toLowerCase();
        if (!uscEmail.test(email)) {
            showMessage("Enter your USC email above first.", false);
            emailInput.focus();
            return;
        }
        resendButton.disabled = true;
        post("api/verify-email/resend", { email: email })
            .then(function (data) {
                if (data.alreadyVerified) {
                    showMessage("This email is already verified. You can log in.", true);
                    resendButton.disabled = false;
                    return;
                }
                showMessage("We sent a new code to " + email + ".", true);
                codeInput.value = "";
                codeInput.focus();
                startCountdown(RESEND_WAIT);
            })
            .catch(function (error) {
                showMessage(error.message, false);
                resendButton.disabled = false;
            });
    });

    // Fill in the email from the address bar, then take it out of the URL
    var params = new URLSearchParams(window.location.search);
    var fromLink = (params.get("email") || "").trim();
    if (fromLink) {
        emailInput.value = fromLink;
        intro.textContent = "We emailed a 6-digit code to " + fromLink + ". Enter it below.";
        history.replaceState(null, "", window.location.pathname);
        codeInput.focus();
        if (params.get("sent") === "1") {
            startCountdown(RESEND_WAIT); // a code was just sent
        }
    } else {
        emailInput.focus();
    }
})();
