-- Initialization script for PostgreSQL databases
-- This script runs automatically when PostgreSQL container starts for the first time
-- Note: The postalhub user already exists (created as POSTGRES_USER in docker-compose.yml)
-- and postalhub_billing already exists (created as POSTGRES_DB in docker-compose.yml)

-- Create database for orchestrator-service (OrqueIO)
CREATE DATABASE postalhub_orchestrator OWNER postalhub;

-- Create database for production-service
CREATE DATABASE postalhub_production OWNER postalhub;

-- Create database for shipping-service
CREATE DATABASE postalhub_shipping OWNER postalhub;

-- Grant privileges on all databases to postalhub user
GRANT ALL PRIVILEGES ON DATABASE postalhub_billing TO postalhub;
GRANT ALL PRIVILEGES ON DATABASE postalhub_orchestrator TO postalhub;
GRANT ALL PRIVILEGES ON DATABASE postalhub_production TO postalhub;
GRANT ALL PRIVILEGES ON DATABASE postalhub_shipping TO postalhub;

-- Grant schema privileges for postalhub_orchestrator
\c postalhub_orchestrator;
GRANT ALL ON SCHEMA public TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO postalhub;

-- Grant schema privileges for postalhub_production
\c postalhub_production;
GRANT ALL ON SCHEMA public TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO postalhub;

-- Grant schema privileges for postalhub_shipping
\c postalhub_shipping;
GRANT ALL ON SCHEMA public TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO postalhub;

-- Grant schema privileges for postalhub_billing
\c postalhub_billing;
GRANT ALL ON SCHEMA public TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO postalhub;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO postalhub;

-- Success message
SELECT 'PostalHub databases initialized successfully: postalhub_orchestrator, postalhub_production, postalhub_shipping, postalhub_billing' AS status;
