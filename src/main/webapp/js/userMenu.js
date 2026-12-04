/*
 * The small menu under the logged-in user's name in the header (Log Out and friends).
 *
 *   TrojanUserMenu.attach(button, menu, {
 *       onLoggedOut: function () { ... }   // after POST api/logout succeeds
 *   });
 *
 * button: opens and closes the menu; give it aria-controls="<menu id>" and aria-expanded="false".
 * menu:   starts with the hidden attribute. A button inside it with data-action="logout" logs out.
 * The menu closes on Escape, on a click outside it, and when keyboard focus moves away.
 */
(function () {
	"use strict";

	// Ends the session on the server. Resolves when done, rejects if the server couldn't be reached.
	function logOut() {
		return fetch("api/logout", {
			method: "POST",
			credentials: "same-origin",
			headers: { "Accept": "application/json" }
		}).then(function (response) {
			if (!response.ok) {
				throw new Error("Logout failed (" + response.status + ")");
			}
		});
	}

	function attach(button, menu, options) {
		options = options || {};

		function isOpen() {
			return !menu.hidden;
		}

		function open() {
			menu.hidden = false;
			button.setAttribute("aria-expanded", "true");
			var first = menu.querySelector("a, button:not([disabled])");
			if (first) {
				first.focus();
			}
		}

		function close(returnFocus) {
			if (!isOpen()) {
				return;
			}
			menu.hidden = true;
			button.setAttribute("aria-expanded", "false");
			if (returnFocus) {
				button.focus();
			}
		}

		button.addEventListener("click", function () {
			if (isOpen()) {
				close(false);
			} else {
				open();
			}
		});

		document.addEventListener("click", function (event) {
			if (isOpen() && !menu.contains(event.target) && !button.contains(event.target)) {
				close(false);
			}
		});

		// Listens before the page's own Escape handling (capture), so Escape only closes the menu
		// and not also, say, the spot that's open on the map
		document.addEventListener("keydown", function (event) {
			if (event.key === "Escape" && isOpen()) {
				event.stopPropagation();
				close(true);
			}
		}, true);

		// Tabbing out of the menu closes it (clicks are handled above)
		menu.addEventListener("focusout", function (event) {
			var next = event.relatedTarget;
			if (next && !menu.contains(next) && next !== button) {
				close(false);
			}
		});

		// Clicking a menu item closes the menu
		menu.addEventListener("click", function (event) {
			var item = event.target.closest("a, button");
			if (item && item.getAttribute("data-action") !== "logout") {
				close(false);
			}
		});

		var logoutButton = menu.querySelector('[data-action="logout"]');
		if (logoutButton) {
			var label = logoutButton.textContent;
			logoutButton.addEventListener("click", function () {
				logoutButton.disabled = true;
				logoutButton.textContent = "Logging out...";
				logOut().then(function () {
					close(false);
					logoutButton.disabled = false;
					logoutButton.textContent = label;
					if (options.onLoggedOut) {
						options.onLoggedOut();
					}
				}).catch(function (error) {
					console.error("Could not log out:", error);
					logoutButton.disabled = false;
					logoutButton.textContent = "Couldn't log out. Try again";
				});
			});
		}

		return { open: open, close: close };
	}

	window.TrojanUserMenu = { attach: attach, logOut: logOut };
})();
