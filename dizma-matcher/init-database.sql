-- Create database if it doesn't exist
CREATE DATABASE IF NOT EXISTS matchdb;

-- Use the database
USE matchdb;

-- Grant all privileges to root user
GRANT ALL PRIVILEGES ON matchdb.* TO 'root'@'%';
GRANT ALL PRIVILEGES ON matchdb.* TO 'root'@'localhost';

-- Flush privileges
FLUSH PRIVILEGES;

-- Show confirmation
SELECT 'Database matchdb created successfully!' AS message; 