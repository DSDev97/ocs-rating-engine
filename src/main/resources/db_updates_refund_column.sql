-- Add refund_amount column to tblm_reservation table
ALTER TABLE tblm_reservation 
ADD COLUMN refund_amount DECIMAL(15,4) DEFAULT 0.0000 COMMENT 'Unused reservation amount refunded to customer';

-- Verify the column was added
SELECT COLUMN_NAME, DATA_TYPE, COLUMN_DEFAULT, IS_NULLABLE 
FROM INFORMATION_SCHEMA.COLUMNS 
WHERE TABLE_NAME = 'tblm_reservation' 
AND COLUMN_NAME = 'refund_amount';
