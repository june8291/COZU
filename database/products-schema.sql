USE cozu_db;

CREATE TABLE IF NOT EXISTS products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_email VARCHAR(254) NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(100) NOT NULL,
    style VARCHAR(100) NOT NULL,
    footwear_function TEXT NOT NULL,
    materials TEXT NOT NULL,
    care_instructions TEXT NOT NULL,
    country_origin VARCHAR(100) NOT NULL,
    manufactured_and_marketed_by VARCHAR(200) NOT NULL,
    technology TEXT NOT NULL,
    insole TEXT NOT NULL,
    minimum_order_quantity INT UNSIGNED NOT NULL,
    sampling_lead_time VARCHAR(100) NOT NULL,
    bulk_production_lead_time VARCHAR(100) NOT NULL,
    monthly_capacity INT UNSIGNED NOT NULL,
    image_content_type VARCHAR(100) NULL,
    image_data LONGBLOB NULL,
    featured TINYINT(1) NOT NULL DEFAULT 0,
    status ENUM('draft', 'published', 'hidden') NOT NULL DEFAULT 'draft',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_products_public_catalogue (status, category, style),
    KEY idx_products_featured (status, featured),
    KEY idx_products_owner (owner_email)
);

CREATE TABLE IF NOT EXISTS product_images (
    product_id BIGINT NOT NULL,
    image_index TINYINT UNSIGNED NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    image_data LONGBLOB NOT NULL,
    PRIMARY KEY (product_id, image_index),
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id)
        REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT chk_product_image_index CHECK (image_index BETWEEN 0 AND 6)
);

CREATE TABLE IF NOT EXISTS product_categories (
    category_key VARCHAR(100) NOT NULL,
    category_name VARCHAR(100) NOT NULL,
    display_order INT NOT NULL DEFAULT 1,
    PRIMARY KEY (category_key),
    UNIQUE KEY uq_product_category_name (category_name)
);

CREATE TABLE IF NOT EXISTS product_styles (
    category_key VARCHAR(100) NOT NULL,
    style_key VARCHAR(100) NOT NULL,
    style_name VARCHAR(100) NOT NULL,
    display_order INT NOT NULL DEFAULT 1,
    PRIMARY KEY (category_key, style_key),
    UNIQUE KEY uq_product_style_name (category_key, style_name),
    CONSTRAINT fk_product_styles_category FOREIGN KEY (category_key)
        REFERENCES product_categories(category_key) ON DELETE CASCADE
);

INSERT IGNORE INTO product_categories (category_key, category_name, display_order) VALUES
    ('men', 'Men', 1), ('women', 'Women', 2), ('kids', 'Kids', 3);

INSERT IGNORE INTO product_styles (category_key, style_key, style_name, display_order) VALUES
    ('men', 'running', 'Running', 1), ('men', 'sneakers', 'Sneakers', 2),
    ('men', 'trail-hikers', 'Trail hikers', 3), ('men', 'boots', 'Boots', 4),
    ('women', 'running', 'Running', 1), ('women', 'sneakers', 'Sneakers', 2),
    ('women', 'trail-hikers', 'Trail hikers', 3), ('women', 'boots', 'Boots', 4),
    ('kids', 'running', 'Running', 1), ('kids', 'sneakers', 'Sneakers', 2),
    ('kids', 'trail-hikers', 'Trail hikers', 3), ('kids', 'boots', 'Boots', 4);
