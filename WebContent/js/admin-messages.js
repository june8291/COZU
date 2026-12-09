(() => {
	const list = document.getElementById("admin-messages-list");
	const messageStatus = document.getElementById("messages-status");
	const emailStatus = document.getElementById("email-settings-status");
	const emailForm = document.getElementById("notification-email-form");
	const emailInput = document.getElementById("notification-email");
	const saveButton = document.getElementById("save-message-statuses");
	const sendButton = document.getElementById("send-selected-messages");
	if (!list || !messageStatus || !emailStatus || !emailForm || !emailInput || !saveButton || !sendButton) return;

	let csrfToken = "";

	function showStatus(target, message, isError = false) {
		target.textContent = message;
		target.hidden = !message;
		target.classList.toggle("catalogue-error", isError);
	}

	function checkbox(labelText, className, checked, idValue) {
		const label = document.createElement("label");
		label.className = "admin-message-checkbox";
		const input = document.createElement("input");
		input.type = "checkbox";
		input.className = className;
		input.checked = checked;
		input.dataset.messageId = String(idValue);
		label.append(input, document.createTextNode(labelText));
		return label;
	}

	function renderMessage(message) {
		const card = document.createElement("article");
		card.className = "admin-message-card";
		const heading = document.createElement("div");
		heading.className = "admin-message-heading";
		const title = document.createElement("h4");
		title.textContent = message.companyName + " — " + message.name;
		const time = document.createElement("time");
		time.dateTime = message.createdAt;
		const received = new Date(message.createdAt.replace(" ", "T"));
		time.textContent = Number.isNaN(received.getTime()) ? message.createdAt
			: new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(received);
		heading.append(title, time);
		const contact = document.createElement("p");
		contact.className = "admin-message-contact";
		contact.textContent = [message.email, "Contact: " + message.contactNo, "Mobile: " + message.mobileNo].join(" · ");
		const body = document.createElement("p");
		body.className = "admin-message-body";
		body.textContent = message.message;
		const controls = document.createElement("div");
		controls.className = "admin-message-controls";
		controls.append(
			checkbox("Processed", "processed-message-checkbox", message.processed, message.id),
			checkbox("Select to email", "send-message-checkbox", false, message.id)
		);
		card.append(heading, contact, body, controls);
		return card;
	}

	function post(parameters) {
		parameters.set("csrfToken", csrfToken);
		return fetch("administrator-messages", {
			method: "POST",
			credentials: "same-origin",
			cache: "no-store",
			headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
			body: parameters.toString()
		}).then(async response => {
			const data = await response.json();
			if (!response.ok) throw new Error(data.message || "The request could not be completed.");
			return data;
		});
	}

	saveButton.addEventListener("click", () => {
		const parameters = new URLSearchParams({ action: "save-processed" });
		const statuses = list.querySelectorAll(".processed-message-checkbox");
		if (!statuses.length) {
			showStatus(messageStatus, "There are no messages to update.", true);
			return;
		}
		statuses.forEach(input => {
			parameters.append("id", input.dataset.messageId);
			parameters.append("processed", String(input.checked));
		});
		post(parameters).then(data => showStatus(messageStatus, data.message))
			.catch(error => showStatus(messageStatus, error.message, true));
	});

	sendButton.addEventListener("click", () => {
		const selected = list.querySelectorAll(".send-message-checkbox:checked");
		if (!selected.length) {
			showStatus(messageStatus, "Select at least one message to email.", true);
			return;
		}
		const parameters = new URLSearchParams({ action: "send-selected" });
		selected.forEach(input => parameters.append("id", input.dataset.messageId));
		sendButton.disabled = true;
		post(parameters).then(data => showStatus(messageStatus, data.message))
			.catch(error => showStatus(messageStatus, error.message, true))
			.finally(() => sendButton.disabled = false);
	});

	emailForm.addEventListener("submit", event => {
		event.preventDefault();
		const parameters = new URLSearchParams({
			action: "update-email",
			recipientEmail: emailInput.value.trim()
		});
		post(parameters).then(data => showStatus(emailStatus, data.message))
			.catch(error => showStatus(emailStatus, error.message, true));
	});

	fetch("administrator-messages", { credentials: "same-origin", cache: "no-store" })
		.then(async response => {
			if (!response.ok) throw new Error("Messages and email settings could not be loaded. Check database setup.");
			return response.json();
		})
		.then(data => {
			csrfToken = data.csrfToken || "";
			emailInput.value = data.recipientEmail || "";
			list.replaceChildren();
			if (!data.messages || data.messages.length === 0) {
				const empty = document.createElement("p");
				empty.className = "empty-catalogue";
				empty.textContent = "There are no public messages yet.";
				list.appendChild(empty);
				return;
			}
			data.messages.forEach(message => list.appendChild(renderMessage(message)));
		})
		.catch(error => {
			const message = document.createElement("p");
			message.className = "catalogue-error";
			message.textContent = error.message;
			list.replaceChildren(message);
		});
})();
