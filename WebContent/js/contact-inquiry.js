(() => {
	const productId = new URLSearchParams(location.search).get("productId");
	const messageField = document.getElementById("message");
	if (!productId || !messageField) return;

	fetch("products", { credentials: "same-origin", cache: "no-store" })
		.then(response => {
			if (!response.ok) throw new Error("Could not load product details.");
			return response.json();
		})
		.then(data => {
			const product = (data.publicProducts || []).find(item => String(item.id) === productId);
			if (!product) return;
			const category = (data.filterLevels || []).find(item => item.key === product.category);
			const style = category?.styles.find(item => item.key === product.style);
			messageField.value = [
				"Product enquiry",
				"Product name: " + product.name,
				"Category: " + (category?.name || product.category),
				"Style: " + (style?.name || product.style),
				"Materials: " + product.materials,
				"",
				"Order quantity (pairs): ",
				"Delivery destination: ",
				"",
				"Additional message: "
			].join("\n");
			messageField.focus();
		});
})();
