# Database Connection Guide

## Connection Details

- **Host**: localhost (or 127.0.0.1)
- **Port**: 3307 (not 3306!)
- **Database**: matchdb
- **Username**: root
- **Password**: your_password

## IntelliJ Database Plugin Configuration

1. Open Database tool window (View → Tool Windows → Database)
2. Click + → Data Source → MySQL
3. Configure as follows:
   ```
   Host: localhost (or 127.0.0.1)
   Port: 3307
   Database: matchdb
   User: root
   Password: your_password
   ```
4. In the "Advanced" tab, add these properties:
   ```
   useSSL=false
   allowPublicKeyRetrieval=true
   ```

## Troubleshooting Connection Issues

### 1. Restart Docker Container
```bash
# Stop the container
docker-compose down

# Start fresh
docker-compose up -d

# Check if container is running
docker ps

# Check logs
docker logs dizma-matcher-mysql
```

### 2. Test Connection from Command Line
```bash
# Test from host machine
mysql -h 127.0.0.1 -P 3307 -u root -pyour_password matchdb

# If you have MySQL client in Docker
docker exec -it dizma-matcher-mysql mysql -u root -pyour_password matchdb
```

### 3. Check MySQL User Permissions
```sql
-- Connect to MySQL first, then run:
SELECT user, host FROM mysql.user WHERE user='root';

-- Should show:
-- root | %
-- root | localhost

-- If not, grant permissions:
GRANT ALL PRIVILEGES ON *.* TO 'root'@'%' IDENTIFIED BY 'your_password' WITH GRANT OPTION;
FLUSH PRIVILEGES;
```

### 4. Alternative Connection Methods

If localhost doesn't work, try:
- `127.0.0.1` instead of `localhost`
- `host.docker.internal` (if running from another Docker container)
- Your machine's actual IP address

### 5. Check Port Availability
```bash
# Windows
netstat -an | findstr :3307

# Linux/Mac
netstat -an | grep :3307
# or
lsof -i :3307
```

### 6. Spring Boot Application Connection

Make sure your application.properties has:
```properties
spring.datasource.url=jdbc:mysql://localhost:3307/matchdb?useSSL=false&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=your_password
```

### Common Issues and Solutions

1. **"Access denied for user 'root'@'172.18.0.1'"**
   - This IP is from Docker's internal network
   - Solution: Use 127.0.0.1 instead of localhost in IntelliJ

2. **"Can't connect to MySQL server"**
   - Check if container is running: `docker ps`
   - Check if port 3307 is available
   - Firewall might be blocking the connection

3. **"Unknown database 'matchdb'"**
   - Database might not be created yet
   - Restart container to ensure initialization scripts run

4. **SSL/TLS Issues**
   - Add `useSSL=false` to connection string
   - Add `allowPublicKeyRetrieval=true` for MySQL 8.0 