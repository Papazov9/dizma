-- Add store_location column to bank_transactions table
ALTER TABLE bank_transactions ADD COLUMN store_location VARCHAR(100);
 
-- Update existing records with UNKNOWN store location
UPDATE bank_transactions SET store_location = 'UNKNOWN' WHERE store_location IS NULL; 