# Dizma Matcher

A Spring Boot application for matching bank transactions with invoice records, supporting complex payment scenarios.

## Overview

This application processes three types of Excel files:
1. Bank Statement files (e.g. Алианц-12-2024.xlsx)
2. Invoice Report files (e.g. отчет по раб места 12,24.xlsx)
3. Invoice Metadata files with order numbers, expedition notes, and payment scenario codes

The system matches transactions with invoices based on several criteria and classifies them into different payment scenarios:

- Direct sales (1 payment = 1 invoice)
- Prepayments (order exists, invoice/expedition follows later)
- Final payments (after prepayment, second transaction closes the invoice/order)

## Features

- Process all credit (K) transactions, not just POS transactions
- Match transactions to invoices based on amount (±1.00) and date (±3 days)
- Extract store location from terminal IDs in transaction descriptions
- Enrich invoice data with metadata (order numbers, expedition notes, scenario codes)
- Link related transactions and invoices into payment groups
- Classify payment groups based on scenario codes and available data
- Handle complex payment scenarios (prepayments, multi-invoice payments, split payments)
- Calculate confidence scores for matches
- Support manual linking of transactions and invoices
- Auto-suggest likely matches with confidence scoring
- Scheduled periodic matching for previously unmatched records
- Reporting and Excel export capabilities

## Auto-Suggestions

The system provides intelligent suggestions for matching transactions and invoices:

- Prioritizes matches based on amount, date, and store location
- Provides confidence scoring (0-100%) for each suggested match
- Identifies exact matches vs. close matches (e.g., by date or amount)
- Automatically flags high-confidence matches for quick operator review
- API endpoints return sorted suggestions by confidence score

## Scheduled Matching

The system includes background processes that periodically try to match previously unmatched records:

- Regular matching job runs every 12 hours
- Deep matching with more aggressive rules runs nightly at 3 AM
- Useful when new data is uploaded that might match previously unmatched records
- Logs statistics about newly matched records

## Reporting & Exports

The system provides comprehensive reporting tools:

- Dashboard summary statistics for quick overview
- Classification breakdowns (direct sales, prepayments, final payments)
- Excel export of payment groups with all details
- Excel export of unmatched transactions and invoices
- Store location distribution analytics

## Store Location Mapping

The system extracts store locations from bank transactions by identifying terminal IDs in the description:

- 8-digit numeric codes (e.g., 93993842) are mapped to physical stores
- V-prefixed codes (e.g., V5200031) identify online transactions
- The mapping includes stores like "Център за матраци", "Магазин Тракия", etc.
- Transactions with identifiable store locations get higher confidence scores
- Store matching improves accuracy when amounts and dates are not unique

## Technologies

- Spring Boot 3.2+
- Java 17+
- Spring Data JPA
- MySQL database
- Apache POI (for Excel processing)
- Lombok
- MapStruct

## Setup

### Prerequisites

- Java 17 or higher
- Maven
- Docker and Docker Compose (for the MySQL database)

### Database Setup with Docker

The project includes a Docker Compose file for quickly setting up the MySQL database.

#### Using convenience scripts:

**Linux/macOS:**
```bash
# Start the database
./start-db.sh

# Stop the database
./stop-db.sh
```

**Windows:**
```cmd
# Start the database
start-db.bat

# Stop the database
stop-db.bat
```

#### Manual setup:
```bash
# Start the MySQL container
docker-compose up -d

# Check that the container is running
docker-compose ps

# View logs if needed
docker-compose logs -f mysql

# Stop the container when done
docker-compose down
```

Once the MySQL container is running, the application can connect to it using the configured settings in application.properties.

### Database Configuration

Update the database configuration in `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/matchdb
spring.datasource.username=root
spring.datasource.password=your_password
```

### Building the Application

```bash
mvn clean install
```

### Running the Application

```bash
mvn spring-boot:run
```

The application will be available at http://localhost:8081

## API Endpoints

### File Upload

- `POST /api/upload` - Upload bank statements, invoices, and metadata files
  - Parameters:
    - `bankFile`: Bank statement Excel file (multipart)
    - `invoiceFile`: Invoice report Excel file (multipart)
    - `metadataFile`: Invoice metadata Excel file (multipart)

- `POST /api/upload/single` - Upload a single file with type parameter
  - Parameters:
    - `file`: The Excel file to upload (multipart)
    - `fileType`: Type of file (`bank`, `invoice`, or `metadata`)

### Payment Groups

- `GET /api/payment-groups` - Get all payment groups
- `GET /api/payment-groups/{id}` - Get payment group by ID
- `GET /api/payment-groups/classification/{classification}` - Get payment groups by classification
- `GET /api/payment-groups/confidence?minConfidence=0.8` - Get high confidence payment groups
- `GET /api/payment-groups/summary` - Get summary statistics for payment groups
- `POST /api/payment-groups/{id}/link-transaction/{transactionId}` - Link a transaction to a payment group
- `POST /api/payment-groups/{id}/link-invoice/{invoiceId}` - Link an invoice to a payment group

### Match Suggestions

- `GET /api/suggestions/transaction/{id}` - Get suggested invoice matches for a specific transaction
- `GET /api/suggestions/invoice/{id}` - Get suggested transaction matches for a specific invoice
- `GET /api/suggestions/all?minConfidence=0.7` - Get all high-confidence suggested matches

### Reports & Exports

- `GET /api/reports/summary` - Get summary statistics for dashboard display
- `GET /api/reports/export/payment-groups` - Export all payment groups to Excel
- `GET /api/reports/export/unmatched-transactions` - Export unmatched transactions to Excel

### Other Endpoints

- `GET /api/unmatched/bank` - Get bank transactions with no match
- `GET /api/unmatched/invoice` - Get invoices with no match
- `GET /api/match` - Trigger the matching process manually

## Payment Classifications

The system classifies payment groups into one of these types:

- `DIRECT_SALE`: Single payment directly matching an invoice, usually with expedition note (ЕБ)
- `PREPAYMENT`: Payment made in advance, linked to an order number without expedition note
- `FINAL_PAYMENT`: Second payment that completes a transaction after a prepayment
- `UNMATCHED`: No reliable pairing could be found

## Payment Scenario Codes

The metadata file can include scenario codes that define expected payment flows:

- D1-D6: Direct sale scenarios (one-time full payment)
- C1-C10: Complex scenarios (multiple payments)

Examples:
- D1: 100% Cash, direct sale
- C1: Cash (prepay) + Cash (top-up)
- C5: Card (prepay) + Card (top-up)
- C8: No prepayment, cash on delivery

## Authentication

The application uses HTTP Basic Authentication:
- Username: `admin`
- Password: `admin123`

For API requests, include the following header:
```
Authorization: Basic YWRtaW46YWRtaW4xMjM=
```

## Notes

- The system now processes all credit transactions, not just POS transactions
- POS matches are still tracked for confidence scoring but are not a requirement
- The system attempts to match with a tolerance of ±1.00 in amount and ±3 days in date
- Terminal IDs in transaction descriptions are used to determine store locations
- All endpoints except Actuator endpoints require authentication 