(() => {
	const container = document.getElementById("featured-products");
	const showcase = document.getElementById("featured-showcase");
	let filterLevels = [];

	function el(tag, className, text) {
		const node = document.createElement(tag);
		if (className) node.className = className;
		if (text !== undefined) node.textContent = text;
		return node;
	}

	function productLink(product) {
		return "product.html?productId=" + encodeURIComponent(product.id);
	}

	function renderProduct(product) {
		const article = el("article", "featured-product");
		const description = el("div", "featured-product-description");
		const category = filterLevels.find(item => item.key === product.category);
		const style = category?.styles.find(item => item.key === product.style);
		description.appendChild(el("span", "eyebrow", (category?.name || product.category) + " / " + (style?.name || product.style)));

		const title = el("h2");
		const titleLink = el("a", "featured-product-link", product.name);
		titleLink.href = productLink(product);
		title.appendChild(titleLink);
		description.appendChild(title);
		description.appendChild(el("p", "", product.footwearFunction));
		description.appendChild(el("p", "", "Materials: " + product.materials));
		const button = el("a", "shop-button", "View product details");
		button.href = productLink(product);
		description.appendChild(button);
		if (product.pictureUrl) {
			const imageLink = el("a", "featured-product-picture");
			imageLink.href = productLink(product);
			const image = el("img", "featured-product-image");
			image.src = product.pictureUrl;
			image.alt = product.name;
			image.loading = "lazy";
			imageLink.appendChild(image);
			article.appendChild(imageLink);
		} else {
			article.appendChild(el("div", "featured-product-picture featured-product-placeholder", "COZU"));
		}
		article.appendChild(description);
		return article;
	}

	fetch("products", { credentials: "same-origin", cache: "no-store" })
		.then(response => {
			if (!response.ok) throw new Error("Featured products unavailable");
			return response.json();
		})
		.then(data => {
			filterLevels = data.filterLevels || [];
			const products = data.featuredProducts || [];
			container.replaceChildren();
			if (!products.length) {
				showcase.hidden = true;
				return;
			}
			showcase.hidden = false;
			products.forEach(product => container.appendChild(renderProduct(product)));
		})
		.catch(() => {
			showcase.hidden = true;
		});
})();
