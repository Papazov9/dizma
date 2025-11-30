@echo off
echo Creating matchdb database...
docker exec dizma-matcher-mysql mysql -u root -pyour_password -e "CREATE DATABASE IF NOT EXISTS matchdb; SHOW DATABASES;"
echo Done! Try connecting again. 