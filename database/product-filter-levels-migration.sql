USE cozu_db;

ALTER TABLE products
    MODIFY COLUMN category VARCHAR(100) NOT NULL,
    MODIFY COLUMN style VARCHAR(100) NOT NULL;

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
