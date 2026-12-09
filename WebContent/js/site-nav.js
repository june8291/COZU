(() => {
	const nav = document.querySelector("[data-auth-nav]");
	if (!nav) return;

	const sharedLinks = [
		["Home", "index.html"],
		["About", "about.html"],
		["Products & Capabilities", "product.html"],
		["Contact", "contact.html"]
	];

	function addLink(label, href, active = false) {
		const link = document.createElement("a");
		link.textContent = label;
		link.href = href;
		if (active) {
			link.classList.add("active");
			link.setAttribute("aria-current", "page");
		}
		nav.appendChild(link);
	}

	fetch("auth-status", { credentials: "same-origin", cache: "no-store" })
		.then(response => response.ok ? response.text() : Promise.reject())
		.then(status => {
			const authStatus = status.trim();
			const currentPage = location.pathname.split("/").pop() || "index.html";
			if (authStatus === "password-change-required") {
				if (!location.pathname.endsWith("/change-password")) {
					location.assign("change-password");
					return;
				}
				nav.replaceChildren();
				addLink("Logout", "logout");
				return;
			}
			const signedIn = authStatus === "authenticated" || authStatus === "administrator";
			const isAdministrator = authStatus === "administrator";
			nav.replaceChildren();
			if (!signedIn) {
				addLink("Login", "login.html", currentPage === "login.html");
			}

			for (const [label, href] of sharedLinks) {
				addLink(label, href, currentPage === href);
			}
			if (isAdministrator) addLink("Administrator", "administrator.html", currentPage === "administrator.html");
			if (signedIn) addLink("Logout", "logout");
		})
		.catch(() => {});
})();
