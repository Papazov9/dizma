@echo off
echo Fixing MySQL database issue...
echo.

REM Stop the container
echo Stopping MySQL container...
docker-compose down

REM Remove the old volume to start fresh (optional - uncomment if needed)
REM echo Removing old data volume...
REM docker volume rm dizma-matcher-mysql-data

REM Start the container
echo Starting MySQL container...
docker-compose up -d

REM Wait for MySQL to be ready
echo Waiting for MySQL to start (15 seconds)...
timeout /t 15 /nobreak > nul

REM Create database manually if it doesn't exist
echo Creating database if it doesn't exist...
docker exec dizma-matcher-mysql mysql -u root -pyour_password -e "CREATE DATABASE IF NOT EXISTS matchdb;"

REM Verify database exists
echo.
echo Verifying database...
docker exec dizma-matcher-mysql mysql -u root -pyour_password -e "SHOW DATABASES;"

echo.
echo Database fix complete! You should now be able to connect to:
echo Host: 127.0.0.1
echo Port: 3307
echo Database: matchdb
echo Username: root
echo Password: your_password
echo.
pause 