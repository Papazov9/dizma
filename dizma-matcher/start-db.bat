@echo off
echo Starting MySQL database for Dizma Matcher...
docker-compose up -d mysql

echo Waiting for MySQL to be ready...
timeout /t 5 /nobreak > nul

echo Checking MySQL container status:
docker-compose ps

echo.
echo Database is ready. You can now start the Spring Boot application.
echo Use 'mvn spring-boot:run' to start the application 