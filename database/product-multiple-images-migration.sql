USE cozu_db;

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

INSERT IGNORE INTO product_images (product_id, image_index, content_type, image_data)
SELECT id, 0, image_content_type, image_data
FROM products
WHERE image_data IS NOT NULL AND image_content_type IS NOT NULL;
