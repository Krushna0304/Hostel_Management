-- SaaS Owner Subscription System Database Migration
-- Created: 2026-09-27
-- Purpose: Add subscription management tables and columns for hostel owner SaaS platform
-- Tables: subscription_plans, subscription_plan_features, subscription_payments, subscription_invoices
-- Modified Tables: owner_subscriptions (18 new columns added)

-- ============================================================================
-- 1. CREATE TABLE: subscription_plans
-- ============================================================================
CREATE TABLE subscription_plans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    price_monthly DECIMAL(10, 2) NOT NULL,
    price_annual DECIMAL(10, 2),
    trial_days INT DEFAULT 0,
    max_hostels INT,
    max_users INT,
    max_bookings_per_month INT,
    storage_gb INT,
    api_rate_limit_per_hour INT,
    is_active BOOLEAN DEFAULT TRUE NOT NULL,
    is_custom BOOLEAN DEFAULT FALSE NOT NULL,
    billing_interval VARCHAR(50),
    setup_fee DECIMAL(10, 2),
    metadata TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT fk_subscription_plans_created_by FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_subscription_plans_updated_by FOREIGN KEY (updated_by) REFERENCES users(id)
);

CREATE INDEX idx_subscription_plans_slug ON subscription_plans(slug);
CREATE INDEX idx_subscription_plans_active ON subscription_plans(is_active);
CREATE INDEX idx_subscription_plans_created_at ON subscription_plans(created_at);

-- ============================================================================
-- 2. CREATE TABLE: subscription_plan_features
-- ============================================================================
CREATE TABLE subscription_plan_features (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subscription_plan_id UUID NOT NULL,
    feature_code VARCHAR(255) NOT NULL,
    feature_name VARCHAR(255) NOT NULL,
    description TEXT,
    is_included BOOLEAN DEFAULT FALSE NOT NULL,
    limit_value INT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_plan_features_plan_id FOREIGN KEY (subscription_plan_id) 
        REFERENCES subscription_plans(id) ON DELETE CASCADE,
    CONSTRAINT uq_plan_feature_code UNIQUE (subscription_plan_id, feature_code)
);

CREATE INDEX idx_plan_features_plan_id ON subscription_plan_features(subscription_plan_id);
CREATE INDEX idx_plan_features_code ON subscription_plan_features(feature_code);

-- ============================================================================
-- 3. CREATE TABLE: subscription_payments
-- ============================================================================
CREATE TABLE subscription_payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_subscription_id UUID NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    payment_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    payment_method VARCHAR(50),
    payment_gateway VARCHAR(100),
    transaction_id VARCHAR(255),
    razorpay_payment_id VARCHAR(255),
    razorpay_order_id VARCHAR(255),
    payment_date TIMESTAMP,
    due_date DATE NOT NULL,
    billing_cycle VARCHAR(50),
    invoice_id UUID,
    failure_reason TEXT,
    retry_count INT DEFAULT 0,
    metadata TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT fk_payments_owner_sub FOREIGN KEY (owner_subscription_id) 
        REFERENCES owner_subscriptions(id) ON DELETE CASCADE,
    CONSTRAINT fk_payments_created_by FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_payments_updated_by FOREIGN KEY (updated_by) REFERENCES users(id)
);

CREATE INDEX idx_payments_owner_sub_id ON subscription_payments(owner_subscription_id);
CREATE INDEX idx_payments_status ON subscription_payments(payment_status);
CREATE INDEX idx_payments_due_date ON subscription_payments(due_date);
CREATE INDEX idx_payments_razorpay_id ON subscription_payments(razorpay_payment_id);
CREATE INDEX idx_payments_transaction_id ON subscription_payments(transaction_id);
CREATE INDEX idx_payments_created_at ON subscription_payments(created_at);

-- ============================================================================
-- 4. CREATE TABLE: subscription_invoices
-- ============================================================================
CREATE TABLE subscription_invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_subscription_id UUID NOT NULL,
    invoice_number VARCHAR(255) NOT NULL UNIQUE,
    subscription_payment_id UUID,
    total_amount DECIMAL(10, 2) NOT NULL,
    tax_amount DECIMAL(10, 2) DEFAULT 0,
    discount_amount DECIMAL(10, 2) DEFAULT 0,
    invoice_status VARCHAR(50) NOT NULL DEFAULT 'GENERATED',
    billing_period_start DATE NOT NULL,
    billing_period_end DATE NOT NULL,
    due_date DATE NOT NULL,
    issued_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    sent_date TIMESTAMP,
    paid_date TIMESTAMP,
    invoice_url VARCHAR(500),
    notes TEXT,
    line_items TEXT,
    metadata TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT fk_invoices_owner_sub FOREIGN KEY (owner_subscription_id) 
        REFERENCES owner_subscriptions(id) ON DELETE CASCADE,
    CONSTRAINT fk_invoices_payment FOREIGN KEY (subscription_payment_id) 
        REFERENCES subscription_payments(id) ON DELETE SET NULL,
    CONSTRAINT fk_invoices_created_by FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_invoices_updated_by FOREIGN KEY (updated_by) REFERENCES users(id)
);

CREATE INDEX idx_invoices_owner_sub_id ON subscription_invoices(owner_subscription_id);
CREATE INDEX idx_invoices_invoice_number ON subscription_invoices(invoice_number);
CREATE INDEX idx_invoices_status ON subscription_invoices(invoice_status);
CREATE INDEX idx_invoices_billing_period ON subscription_invoices(billing_period_start, billing_period_end);
CREATE INDEX idx_invoices_due_date ON subscription_invoices(due_date);
CREATE INDEX idx_invoices_created_at ON subscription_invoices(created_at);

-- ============================================================================
-- 5. ALTER TABLE: owner_subscriptions - ADD 18 NEW COLUMNS
-- ============================================================================
-- Note: These columns are added to enhance the owner_subscriptions table with
-- comprehensive subscription tracking while preserving all existing legacy fields.

-- Add relationship to subscription plan
ALTER TABLE owner_subscriptions
ADD COLUMN subscription_plan_id UUID,
ADD CONSTRAINT fk_owner_sub_plan FOREIGN KEY (subscription_plan_id) REFERENCES subscription_plans(id) ON DELETE SET NULL;

-- Add subscription status tracking
ALTER TABLE owner_subscriptions
ADD COLUMN status VARCHAR(50) DEFAULT 'ACTIVE',
ADD COLUMN billing_cycle VARCHAR(50),
ADD COLUMN auto_renew BOOLEAN DEFAULT TRUE;

-- Add trial period tracking
ALTER TABLE owner_subscriptions
ADD COLUMN trial_started_at TIMESTAMP,
ADD COLUMN trial_ends_at TIMESTAMP;

-- Add billing period tracking
ALTER TABLE owner_subscriptions
ADD COLUMN current_billing_period_start DATE,
ADD COLUMN current_billing_period_end DATE,
ADD COLUMN next_renewal_date DATE;

-- Add suspension and grace period tracking
ALTER TABLE owner_subscriptions
ADD COLUMN grace_period_ends_at TIMESTAMP,
ADD COLUMN suspended_at TIMESTAMP;

-- Add usage statistics as JSONB for flexible tracking
ALTER TABLE owner_subscriptions
ADD COLUMN usage_stats JSONB;

-- Add subscription event tracking
ALTER TABLE owner_subscriptions
ADD COLUMN last_event_type VARCHAR(50),
ADD COLUMN last_event_at TIMESTAMP;

-- Add cancellation tracking
ALTER TABLE owner_subscriptions
ADD COLUMN cancellation_reason TEXT,
ADD COLUMN cancelled_at TIMESTAMP;

-- Create indexes on new columns for common queries
CREATE INDEX idx_owner_subs_status ON owner_subscriptions(status);
CREATE INDEX idx_owner_subs_plan_id ON owner_subscriptions(subscription_plan_id);
CREATE INDEX idx_owner_subs_next_renewal ON owner_subscriptions(next_renewal_date);
CREATE INDEX idx_owner_subs_trial_ends ON owner_subscriptions(trial_ends_at);
CREATE INDEX idx_owner_subs_grace_period ON owner_subscriptions(grace_period_ends_at);
CREATE INDEX idx_owner_subs_suspended_at ON owner_subscriptions(suspended_at);
CREATE INDEX idx_owner_subs_cancelled_at ON owner_subscriptions(cancelled_at);

-- ============================================================================
-- 6. VERIFY BACKWARD COMPATIBILITY
-- ============================================================================
-- The following legacy columns remain unchanged in owner_subscriptions:
-- - id (UUID primary key)
-- - owner_id (foreign key to owners)
-- - tier (legacy tier field, may be deprecated in future)
-- - sms_reminders_enabled (legacy feature flag)
-- - max_hostels (legacy limit)
-- - sms_reminder_days (legacy config)
-- - created_at, updated_at (audit timestamps)
--
-- This ensures existing code and queries continue to work without modification.

-- ============================================================================
-- END OF MIGRATION
-- ============================================================================
