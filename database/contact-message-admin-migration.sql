USE cozu_db;

-- Run this once on databases where the message table already exists.
ALTER TABLE `message`
    ADD COLUMN processed TINYINT(1) NOT NULL DEFAULT 0;
