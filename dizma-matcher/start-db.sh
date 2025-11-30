#!/bin/bash

echo "Starting MySQL database for Dizma Matcher..."
docker-compose up -d mysql

echo "Waiting for MySQL to be ready..."
sleep 5

echo "Checking MySQL container status:"
docker-compose ps

echo "Database is ready. You can now start the Spring Boot application."
echo "Use 'mvn spring-boot:run' to start the application" 