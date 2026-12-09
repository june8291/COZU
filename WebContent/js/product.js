(() => {
	const catalogue = document.getElementById("public-catalogue");
	const management = document.getElementById("product-management");
	const managedList = document.getElementById("managed-product-list");
	const form = document.getElementById("product-form");
	const status = document.getElementById("catalogue-status");
	const errorBox = document.getElementById("catalogue-error");
	const cancelEdit = document.getElementById("cancel-edit");
	const addProductButton = document.getElementById("add-product-button");
	const closeProductDialog = document.getElementById("close-product-dialog");
	const productDialog = document.getElementById("product-dialog");
	const productWorkspace = document.querySelector(".product-workspace");
	const bulkPublishForm = document.getElementById("bulk-publish-form");
	const selectAllProducts = document.getElementById("select-all-products");
	const bulkHideForm = document.getElementById("bulk-hide-form");
	const selectAllHide = document.getElementById("select-all-hide");
	const bulkFeaturedForm = document.getElementById("bulk-featured-form");
	const selectAllFeatured = document.getElementById("select-all-featured");
	const categoryFilter = document.getElementById("category-filter");
	const styleFilter = document.getElementById("style-filter");
	const clearFilters = document.getElementById("clear-product-filters");
	const resultSummary = document.getElementById("product-result-summary");
	const productCategory = document.getElementById("product-category");
	const productStyle = document.getElementById("product-style");
	const pictureInput = document.getElementById("product-pictures");
	const imagePreview = document.getElementById("product-image-preview");
	let csrfToken = "";
	let publishedProducts = [];
	let managedProducts = [];
	let filterLevels = [];
	let previewObjectUrls = [];

	function imageSlider(urls, name, className) {
		const slider = element("div", "image-slider " + className);
		const image = element("img", "image-slider-picture");
		image.alt = name;
		image.loading = "lazy";
		const controls = element("div", "image-slider-controls");
		const previous = element("button", "image-slider-arrow", "Previous image");
		previous.type = "button";
		previous.setAttribute("aria-label", "Previous image");
		previous.textContent = "‹";
		const count = element("span", "image-slider-count");
		const next = element("button", "image-slider-arrow", "Next image");
		next.type = "button";
		next.setAttribute("aria-label", "Next image");
		next.textContent = "›";
		let current = 0;
		const show = () => {
			image.src = urls[current];
			count.textContent = (current + 1) + " / " + urls.length;
			previous.disabled = urls.length < 2;
			next.disabled = urls.length < 2;
		};
		previous.addEventListener("click", () => { current = (current + urls.length - 1) % urls.length; show(); });
		next.addEventListener("click", () => { current = (current + 1) % urls.length; show(); });
		controls.append(previous, count, next);
		slider.append(image, controls);
		show();
		return slider;
	}

	function setFormImagePreview(urls) {
		imagePreview.replaceChildren();
		imagePreview.hidden = !urls.length;
		if (urls.length) imagePreview.appendChild(imageSlider(urls, "Product image preview", "form-image-slider"));
	}

	function clearPicturePreview() {
		previewObjectUrls.forEach(url => URL.revokeObjectURL(url));
		previewObjectUrls = [];
		setFormImagePreview([]);
	}

	function categoryName(key) {
		return filterLevels.find(category => category.key === key)?.name || key || "";
	}

	function styleName(categoryKey, styleKey) {
		const category = filterLevels.find(item => item.key === categoryKey);
		return category?.styles.find(style => style.key === styleKey)?.name || styleKey || "";
	}

	function fillSelect(select, entries, emptyLabel, selectedValue = "") {
		if (!select) return;
		select.replaceChildren();
		const empty = element("option", "", emptyLabel);
		empty.value = "";
		select.appendChild(empty);
		entries.forEach(entry => {
			const option = element("option", "", entry.name);
			option.value = entry.key;
			select.appendChild(option);
		});
		select.value = entries.some(entry => entry.key === selectedValue) ? selectedValue : "";
	}

	function populatePublicFilters(categoryKey = "", styleKey = "") {
		fillSelect(categoryFilter, filterLevels, "All categories", categoryKey);
		const category = filterLevels.find(item => item.key === categoryFilter?.value);
		fillSelect(styleFilter, category?.styles || [], "All styles", styleKey);
		if (styleFilter) styleFilter.disabled = !category;
	}

	function populateProductFormFilters(categoryKey = "", styleKey = "") {
		if (!productCategory || !productStyle) return;
		const category = filterLevels.find(item => item.key === categoryKey) || filterLevels[0];
		fillSelect(productCategory, filterLevels, "Select category", category?.key || "");
		const selectedCategory = filterLevels.find(item => item.key === productCategory.value);
		fillSelect(productStyle, selectedCategory?.styles || [], "Select style", styleKey);
	}

	function element(tag, className, text) {
		const node = document.createElement(tag);
		if (className) node.className = className;
		if (text !== undefined) node.textContent = text;
		return node;
	}

	function addDetail(card, label, value) {
		const row = element("p", "product-detail");
		const strong = element("strong", "", label + ": ");
		row.append(strong, document.createTextNode(value));
		card.appendChild(row);
	}

	function productCard(product) {
		const pictureUrls = product.pictureUrls || (product.pictureUrl ? [product.pictureUrl] : []);
		const card = element("article", pictureUrls.length ? "catalogue-product-card has-picture" : "catalogue-product-card");
		card.id = "product-" + product.id;
		if (pictureUrls.length) card.appendChild(imageSlider(pictureUrls, product.name, "catalogue-image-slider"));
		const content = element("div", "product-card-content");
		content.appendChild(element("h4", "", product.name));
		addDetail(content, "Function", product.footwearFunction);
		addDetail(content, "Materials", product.materials);
		addDetail(content, "Care instructions", product.careInstructions);
		addDetail(content, "Country of origin", product.countryOrigin);
		addDetail(content, "Manufactured and marketed by", product.manufacturedAndMarketedBy);
		addDetail(content, "Technology", product.technology);
		addDetail(content, "Insole", product.insole);
		const specs = element("dl", "product-specs");
		[
			["Minimum order", product.minimumOrderQuantity + " pairs"],
			["Sampling", product.samplingLeadTime],
			["Bulk production", product.bulkProductionLeadTime],
			["Monthly capacity", product.monthlyCapacity + " pairs"]
		].forEach(([label, value]) => {
			const term = element("dt", "", label);
			const description = element("dd", "", value);
			specs.append(term, description);
		});
		content.appendChild(specs);
		const inquiry = element("a", "button product-inquiry-button", "Send us a message");
		inquiry.href = "contact.html?productId=" + encodeURIComponent(product.id);
		content.appendChild(inquiry);
		card.appendChild(content);
		return card;
	}

	function renderGroupedProducts(target, products, isPublic) {
		target.replaceChildren();
		if (isPublic && products.length === 0) {
			const hasFilter = categoryFilter.value || styleFilter.value;
			target.appendChild(element("p", "empty-catalogue", hasFilter
				? "No products match these filters. Try another category or style."
				: "No published products yet. Please check back soon."));
			return;
		}
		for (const category of filterLevels) {
			const categoryProducts = products.filter(product => product.category === category.key);
			if (!categoryProducts.length) continue;
			const categorySection = element("section", "catalogue-category");
			categorySection.appendChild(element("h2", "catalogue-category-title", category.name));
			for (const style of category.styles) {
				const styleProducts = categoryProducts.filter(product => product.style === style.key);
				if (!styleProducts.length) continue;
				const styleSection = element("div", "catalogue-style");
				styleSection.appendChild(element("h3", "catalogue-style-title", style.name));
				const grid = element("div", "product-grid");
				styleProducts.forEach(product => grid.appendChild(productCard(product)));
				styleSection.appendChild(grid);
				categorySection.appendChild(styleSection);
			}
			target.appendChild(categorySection);
		}
	}

	function applyFilters() {
		if (!catalogue || !categoryFilter || !styleFilter || !resultSummary) return;
		const category = categoryFilter.value;
		const style = styleFilter.value;
		styleFilter.disabled = !category;
		if (style && !filterLevels.find(item => item.key === category)?.styles.some(item => item.key === style)) {
			styleFilter.value = "";
		}
		const filtered = publishedProducts.filter(product =>
			(!category || product.category === category) && (!style || product.style === style));
		renderGroupedProducts(catalogue, filtered, true);
		const categoryText = category ? " in " + categoryName(category) : "";
		const styleText = style ? " / " + styleName(category, style) : "";
		resultSummary.textContent = "Showing " + filtered.length + " product" + (filtered.length === 1 ? "" : "s")
			+ categoryText + styleText;
	}

	function hiddenField(name, value) {
		const input = element("input");
		input.type = "hidden";
		input.name = name;
		input.value = value;
		return input;
	}

	function featuredSelection(product) {
		const label = element("label", "publish-checkbox-label", "Feature on home page");
		const checkbox = element("input", "featured-checkbox");
		checkbox.type = "checkbox";
		checkbox.checked = product.featured;
		checkbox.name = "featuredProductIds";
		checkbox.value = product.id;
		checkbox.setAttribute("form", "bulk-featured-form");
		label.prepend(checkbox);
		return label;
	}

	function beginEdit(product) {
		form.querySelector('[name="action"]').value = "update";
		form.elements.id.value = product.id;
		form.elements.name.value = product.name;
		populateProductFormFilters(product.category, product.style);
		form.elements.category.value = product.category;
		form.elements.style.value = product.style;
		form.elements.footwearFunction.value = product.footwearFunction;
		form.elements.materials.value = product.materials;
		form.elements.careInstructions.value = product.careInstructions;
		form.elements.countryOrigin.value = product.countryOrigin;
		form.elements.manufacturedAndMarketedBy.value = product.manufacturedAndMarketedBy;
		form.elements.technology.value = product.technology;
		form.elements.insole.value = product.insole;
		pictureInput.value = "";
		clearPicturePreview();
		setFormImagePreview(product.pictureUrls || (product.pictureUrl ? [product.pictureUrl] : []));
		form.elements.minimumOrderQuantity.value = product.minimumOrderQuantity;
		form.elements.samplingLeadTime.value = product.samplingLeadTime;
		form.elements.bulkProductionLeadTime.value = product.bulkProductionLeadTime;
		form.elements.monthlyCapacity.value = product.monthlyCapacity;
		document.getElementById("product-form-title").textContent = "Update product";
		form.querySelector("button[type='submit']").textContent = "Save changes";
		cancelEdit.hidden = false;
		productDialog.showModal();
		form.elements.name.focus();
	}

	function renderManaged(products) {
		managedList.replaceChildren();
		const publishable = products.filter(product => product.status !== "published");
		const hideable = products.filter(product => product.status === "published");
		bulkPublishForm.hidden = publishable.length === 0;
		bulkHideForm.hidden = hideable.length === 0;
		bulkFeaturedForm.hidden = hideable.length === 0;
		selectAllProducts.checked = false;
		selectAllProducts.disabled = publishable.length === 0;
		selectAllHide.checked = false;
		selectAllHide.disabled = hideable.length === 0;
		selectAllFeatured.checked = hideable.length > 0 && hideable.every(product => product.featured);
		selectAllFeatured.disabled = hideable.length === 0;
		if (!products.length) {
			managedList.appendChild(element("p", "empty-catalogue", "You have not created any products yet."));
			return;
		}
		for (const product of products) {
			const item = element("article", "managed-product");
			const titleRow = element("div", "managed-product-title");
			titleRow.append(element("h4", "", product.name));
			titleRow.append(element("span", "product-status status-" + product.status, product.status));
			item.append(titleRow);
			item.appendChild(element("p", "managed-product-category",
				categoryName(product.category) + " / " + styleName(product.category, product.style)));
			const actions = element("div", "managed-product-actions");
			const edit = element("button", "text-button", "Edit");
			edit.type = "button";
			edit.addEventListener("click", () => beginEdit(product));
			actions.appendChild(edit);
			if (product.status === "published") {
				const hideLabel = element("label", "publish-checkbox-label", "Select to hide");
				const hideCheckbox = element("input", "hide-checkbox");
				hideCheckbox.type = "checkbox";
				hideCheckbox.name = "hideProductIds";
				hideCheckbox.value = product.id;
				hideCheckbox.setAttribute("form", "bulk-hide-form");
				hideLabel.prepend(hideCheckbox);
				actions.appendChild(hideLabel);
				actions.appendChild(featuredSelection(product));
			} else {
				const label = element("label", "publish-checkbox-label", "Select to publish");
				const checkbox = element("input", "publish-checkbox");
				checkbox.type = "checkbox";
				checkbox.name = "productIds";
				checkbox.value = product.id;
				checkbox.setAttribute("form", "bulk-publish-form");
				label.prepend(checkbox);
				actions.appendChild(label);
				actions.appendChild(element("p", "feature-unavailable", "Publish this product before adding it to the home showcase."));
			}
			item.appendChild(actions);
			managedList.appendChild(item);
		}
	}

	window.addEventListener("product-filter-levels-updated", event => {
		filterLevels = event.detail || [];
		populatePublicFilters(categoryFilter?.value || "", styleFilter?.value || "");
		populateProductFormFilters(productCategory?.value || "", productStyle?.value || "");
		applyFilters();
		if (managedList) renderManaged(managedProducts);
	});

	function renderStatus() {
		const messages = {
			saved: "Product saved. New products start as drafts until published.",
			published: "Selected products are now published.",
			hidden: "Selected products are hidden and removed from the home showcase.",
			"features-updated": "Home page product features updated.",
			"select-products": "Select at least one draft or hidden product to publish.",
			"select-hide": "Select at least one published product to hide.",
			failed: "The product could not be saved. Please try again.",
			invalid: "Please check the product details and try again."
		};
		status.textContent = messages[new URLSearchParams(location.search).get("status")] || "";
		status.hidden = !status.textContent;
	}

	if (form) form.addEventListener("submit", () => {
		form.elements.csrfToken.value = csrfToken;
	});
	if (pictureInput) pictureInput.addEventListener("change", () => {
		const files = Array.from(pictureInput.files || []);
		if (files.length > 7) {
			pictureInput.value = "";
			clearPicturePreview();
			imagePreview.hidden = false;
			imagePreview.textContent = "Choose up to seven pictures.";
			return;
		}
		previewObjectUrls.forEach(url => URL.revokeObjectURL(url));
		previewObjectUrls = files.map(file => URL.createObjectURL(file));
		setFormImagePreview(previewObjectUrls);
	});
	if (bulkPublishForm) bulkPublishForm.addEventListener("submit", () => {
		bulkPublishForm.elements.csrfToken.value = csrfToken;
	});
	if (bulkHideForm) bulkHideForm.addEventListener("submit", () => {
		bulkHideForm.elements.csrfToken.value = csrfToken;
	});
	if (bulkFeaturedForm) bulkFeaturedForm.addEventListener("submit", () => {
		bulkFeaturedForm.elements.csrfToken.value = csrfToken;
	});
	if (selectAllProducts) selectAllProducts.addEventListener("change", () => {
		managedList.querySelectorAll(".publish-checkbox:not(:disabled)").forEach(checkbox => {
			checkbox.checked = selectAllProducts.checked;
		});
	});
	if (selectAllHide) selectAllHide.addEventListener("change", () => {
		managedList.querySelectorAll(".hide-checkbox:not(:disabled)").forEach(checkbox => {
			checkbox.checked = selectAllHide.checked;
		});
	});
	if (selectAllFeatured) selectAllFeatured.addEventListener("change", () => {
		managedList.querySelectorAll(".featured-checkbox:not(:disabled)").forEach(checkbox => {
			checkbox.checked = selectAllFeatured.checked;
		});
	});
	if (cancelEdit) cancelEdit.addEventListener("click", () => {
		form.reset();
		clearPicturePreview();
		form.querySelector('[name="action"]').value = "create";
		form.elements.id.value = "";
		document.getElementById("product-form-title").textContent = "Add a product";
		form.elements.csrfToken.value = csrfToken;
		form.querySelector("button[type='submit']").textContent = "Save product";
		productDialog.close();
	});
	if (addProductButton) addProductButton.addEventListener("click", () => {
		form.reset();
		clearPicturePreview();
		form.querySelector('[name="action"]').value = "create";
		form.elements.id.value = "";
		form.elements.csrfToken.value = csrfToken;
		populateProductFormFilters();
		document.getElementById("product-form-title").textContent = "Add a product";
		form.querySelector("button[type='submit']").textContent = "Save product";
		productDialog.showModal();
		form.elements.name.focus();
	});
	if (closeProductDialog) closeProductDialog.addEventListener("click", () => productDialog.close());

	if (categoryFilter) categoryFilter.addEventListener("change", () => {
		populatePublicFilters(categoryFilter.value);
		applyFilters();
	});
	if (styleFilter) styleFilter.addEventListener("change", applyFilters);
	if (productCategory) productCategory.addEventListener("change", () => populateProductFormFilters(productCategory.value));
	if (clearFilters) clearFilters.addEventListener("click", () => {
		populatePublicFilters();
		applyFilters();
	});

	renderStatus();
	fetch("products", { credentials: "same-origin", cache: "no-store" })
		.then(response => {
			if (!response.ok) throw new Error("Could not load the catalogue.");
			return response.json();
		})
		.then(data => {
			csrfToken = data.csrfToken || "";
			if (form) form.elements.csrfToken.value = csrfToken;
			if (bulkPublishForm) bulkPublishForm.elements.csrfToken.value = csrfToken;
			if (bulkHideForm) bulkHideForm.elements.csrfToken.value = csrfToken;
			if (bulkFeaturedForm) bulkFeaturedForm.elements.csrfToken.value = csrfToken;
			publishedProducts = data.publicProducts || [];
			managedProducts = data.managedProducts || [];
			filterLevels = data.filterLevels || [];
			populatePublicFilters(categoryFilter?.value || "");
			populateProductFormFilters();
			const requestedProductId = new URLSearchParams(location.search).get("productId");
			const requestedProduct = catalogue
				? publishedProducts.find(product => String(product.id) === requestedProductId)
				: null;
			if (requestedProduct) {
				populatePublicFilters(requestedProduct.category, requestedProduct.style);
			}
			applyFilters();
			if (requestedProduct) {
				requestAnimationFrame(() => {
					const card = document.getElementById("product-" + requestedProduct.id);
					if (card) {
						card.classList.add("product-card-target");
						card.scrollIntoView({ behavior: "smooth", block: "center" });
					}
				});
			}
			const isAdministratorPage = location.pathname.endsWith("/administrator.html");
			if (isAdministratorPage && data.isAdministrator && management) {
				management.hidden = false;
				renderManaged(managedProducts);
			} else if (!isAdministratorPage && productWorkspace) {
				productWorkspace.classList.add("catalogue-only");
			}
		})
		.catch(() => {
			errorBox.hidden = false;
			errorBox.textContent = "The product catalogue could not be loaded. Check the database setup and try again.";
		});
})();
