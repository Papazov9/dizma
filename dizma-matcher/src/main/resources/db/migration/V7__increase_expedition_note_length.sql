-- Increase expedition_note column length to accommodate longer text data
-- This fixes the data truncation error when processing metadata files

ALTER TABLE invoice_metadata 
MODIFY COLUMN expedition_note VARCHAR(500) NULL COMMENT 'Expedition note or remarks from metadata'; 