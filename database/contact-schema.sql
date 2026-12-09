USE cozu_db;

CREATE TABLE IF NOT EXISTS `message` (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    company_name VARCHAR(150) NOT NULL,
    email VARCHAR(254) NOT NULL,
    contact_no VARCHAR(150) NOT NULL,
    mobile_no VARCHAR(150) NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS app_settings (
    setting_key VARCHAR(100) NOT NULL,
    setting_value VARCHAR(500) NOT NULL,
    PRIMARY KEY (setting_key)
);

INSERT INTO app_settings (setting_key, setting_value)
VALUES ('contact_notification_email', 'june8291@gmail.com')
ON DUPLICATE KEY UPDATE setting_value = setting_value;
