-- Quick Setup Script for Other Charges Feature
-- Execute this script to set up the Other Charges functionality

-- Step 1: Create the tables
\i database_migration_other_charges.sql

-- Step 2: Verify tables were created
SELECT 
    table_name, 
    column_count
FROM (
    SELECT 
        table_name,
        COUNT(*) as column_count
    FROM information_schema.columns 
    WHERE table_name IN ('other_charges', 'other_charge_installments')
    GROUP BY table_name
) t
ORDER BY table_name;

-- Step 3: Check if indexes were created
SELECT 
    indexname,
    tablename
FROM pg_indexes 
WHERE tablename IN ('other_charges', 'other_charge_installments')
ORDER BY tablename, indexname;

-- Step 4: Verify the setup
SELECT 
    'Setup Complete!' as status,
    COUNT(*) as other_charges_count
FROM other_charges;

COMMENT ON SCRIPT IS 'Other Charges feature setup completed successfully. You can now use the Other Charges functionality in your hostel management system.';