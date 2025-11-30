-- Add warehouse fields to invoice_metadata table
ALTER TABLE invoice_metadata ADD COLUMN warehouse_code VARCHAR(10);
ALTER TABLE invoice_metadata ADD COLUMN warehouse_name VARCHAR(100); 