-- MediCore Database Migration V5
-- Add Support for INVENTORY_MANAGER Role in 4-Tier RBAC Architecture

COMMENT ON COLUMN users.role IS 'User role: ADMIN, PHARMACIST, CASHIER, INVENTORY_MANAGER';
