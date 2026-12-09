(() => {
	const status = document.getElementById("filter-levels-status");
	const categoryList = document.getElementById("admin-filter-categories");
	const styleList = document.getElementById("admin-filter-styles");
	const categoryForm = document.getElementById("add-category-form");
	const styleForm = document.getElementById("add-style-form");
	const categorySelect = document.getElementById("style-category-select");
	if (!status || !categoryList || !styleList || !categoryForm || !styleForm || !categorySelect) return;

	let csrfToken = "";
	let categories = [];

	function showStatus(message, error = false) {
		status.textContent = message;
		status.hidden = !message;
		status.classList.toggle("catalogue-error", error);
	}

	function request(action, values = {}) {
		const body = new URLSearchParams({ action, csrfToken, ...values });
		return fetch("administrator-product-filters", {
			method: "POST",
			credentials: "same-origin",
			cache: "no-store",
			headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
			body: body.toString()
		}).then(async response => {
			const data = await response.json();
			if (!response.ok) throw new Error(data.message || "The filter level could not be saved.");
			return data;
		});
	}

	function reload(selectedCategory = categorySelect.value, statusMessage = "") {
		return fetch("administrator-product-filters", { credentials: "same-origin", cache: "no-store" })
			.then(async response => {
				if (!response.ok) throw new Error("Product categories and styles could not be loaded.");
				return response.json();
			})
			.then(data => {
				csrfToken = data.csrfToken || "";
				categories = data.categories || [];
				categoryList.replaceChildren();
				categorySelect.replaceChildren();
				categories.forEach(category => {
					const option = document.createElement("option");
					option.value = category.key;
					option.textContent = category.name;
					categorySelect.appendChild(option);
					categoryList.appendChild(renderCategory(category));
				});
				if (categories.some(category => category.key === selectedCategory)) categorySelect.value = selectedCategory;
				renderStyles();
				window.dispatchEvent(new CustomEvent("product-filter-levels-updated", { detail: categories }));
				showStatus(statusMessage);
			})
			.catch(error => showStatus(error.message, true));
	}

	function editCard(name, keyName, keyValue, saveAction, deleteAction, extraKeys = {}) {
		const card = document.createElement("article");
		card.className = "admin-filter-card";
		const form = document.createElement("form");
		form.className = "admin-filter-item";
		const input = document.createElement("input");
		input.type = "text";
		input.name = "name";
		input.value = name;
		input.maxLength = 100;
		input.required = true;
		input.setAttribute("aria-label", "Filter level name");
		const hidden = document.createElement("input");
		hidden.type = "hidden";
		hidden.name = keyName;
		hidden.value = keyValue;
		form.append(input, hidden);
		Object.entries(extraKeys).forEach(([key, value]) => {
			const field = document.createElement("input");
			field.type = "hidden";
			field.name = key;
			field.value = value;
			form.appendChild(field);
		});
		const save = document.createElement("button");
		save.className = "button";
		save.type = "submit";
		save.textContent = "Save name";
		form.appendChild(save);
		form.addEventListener("submit", event => {
			event.preventDefault();
			request(saveAction, Object.fromEntries(new FormData(form).entries()))
				.then(data => reload(categorySelect.value, data.message))
				.catch(error => showStatus(error.message, true));
		});
		const remove = document.createElement("button");
		remove.className = "button secondary-button";
		remove.type = "button";
		remove.textContent = "Delete";
		remove.addEventListener("click", () => {
			if (!window.confirm("Delete this filter level? Existing products using it must be changed first.")) return;
			const values = { [keyName]: keyValue, ...extraKeys };
			request(deleteAction, values)
				.then(data => reload("", data.message))
				.catch(error => showStatus(error.message, true));
		});
		form.appendChild(remove);
		card.appendChild(form);
		return card;
	}

	function renderCategory(category) {
		return editCard(category.name, "categoryKey", category.key,
			"update-category", "delete-category");
	}

	function renderStyles() {
		styleList.replaceChildren();
		const category = categories.find(item => item.key === categorySelect.value);
		if (!category) {
			const empty = document.createElement("p");
			empty.className = "empty-catalogue";
			empty.textContent = "Add a category before adding styles.";
			styleList.appendChild(empty);
			return;
		}
		if (!category.styles.length) {
			const empty = document.createElement("p");
			empty.className = "empty-catalogue";
			empty.textContent = "No styles have been added for this category.";
			styleList.appendChild(empty);
			return;
		}
		category.styles.forEach(style => styleList.appendChild(editCard(style.name, "styleKey", style.key,
			"update-style", "delete-style", { categoryKey: category.key })));
	}

	categorySelect.addEventListener("change", renderStyles);
	categoryForm.addEventListener("submit", event => {
		event.preventDefault();
		const name = new FormData(categoryForm).get("name").trim();
		request("create-category", { name })
			.then(data => { categoryForm.reset(); return reload("", data.message); })
			.catch(error => showStatus(error.message, true));
	});
	styleForm.addEventListener("submit", event => {
		event.preventDefault();
		const name = new FormData(styleForm).get("name").trim();
		const categoryKey = categorySelect.value;
		request("create-style", { name, categoryKey })
			.then(data => { styleForm.reset(); categorySelect.value = categoryKey; return reload(categoryKey, data.message); })
			.catch(error => showStatus(error.message, true));
	});

	reload("");
})();
