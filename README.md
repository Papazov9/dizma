# Dizma Demo Application

This is a full-stack application for matching bank transactions with invoice records.

## Project Structure

- **dizma-app** - Angular frontend
- **dizma-matcher** - Spring Boot backend

## Setup and Running

### 1. Start the MySQL Database

First, start the MySQL database using Docker:

```bash
cd dizma-matcher
./start-db.sh  # On Linux/macOS
# OR
start-db.bat   # On Windows
```

### 2. Run the Backend

```bash
cd dizma-matcher
mvn spring-boot:run
```

The backend will be available at http://localhost:8081/api

### 3. Run the Frontend

```bash
cd dizma-app
npm install
ng serve
```

The frontend will be available at http://localhost:4200

## Authentication

The backend is secured with Basic Authentication:
- Username: `admin`
- Password: `admin123`

## Features

- Upload bank statements and invoice reports as Excel files
- Automatic matching based on amount and date proximity
- View matched records and unmatched items
- Flexible matching algorithm with configurable tolerances

## Technologies

### Frontend
- Angular 17+ with standalone components
- TailwindCSS for styling
- RxJS for reactive programming

### Backend
- Spring Boot 3.2+
- Spring Security with Basic Auth
- Spring Data JPA
- MySQL database
- Apache POI for Excel processing 