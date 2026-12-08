# Employee Leave Management API

A RESTful Employee Leave Management System built with Java 17, Spring Boot, Spring Data JPA, PostgreSQL, and Flyway.

The application allows employees to submit leave requests and managers to approve or reject them. It enforces leave policies, validates dates, calculates working days, checks annual leave balances, and prevents overlapping requests.

## 1. Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Programming language |
| Spring Boot | Application framework |
| Spring Web MVC | REST API development |
| Spring Data JPA | Database access and persistence |
| Hibernate | ORM |
| PostgreSQL | Relational database |
| Flyway | Database schema migrations |
| Jakarta Bean Validation | Request validation |
| Springdoc OpenAPI | API documentation |
| JUnit 5 | Unit and integration testing |
| Testcontainers | PostgreSQL integration testing |
| Maven | Dependency management and build |
| Docker | Database containerization |

## 2. Features

### Leave request management

- Submit new employee leave requests.
- Retrieve a leave request by its ID.
- Retrieve an employee's leave requests.
- Support pagination when retrieving leave requests.
- Approve or reject pending leave requests.

### Leave policy enforcement

The application enforces the following business rules:

1. The leave start date must not be after the end date.
2. Leave requests cannot start in the past.
3. Leave requests must fall within a single calendar year.
4. Saturdays and Sundays are excluded when calculating leave days.
5. Requests containing no working days are rejected.
6. Employees have an annual leave allowance of up to 20 days, configurable per employee.
7. Pending and approved leave requests count against the annual allowance.
8. Employees cannot exceed their remaining annual leave balance.
9. Pending or approved leave requests cannot overlap.
10. Only pending requests can be approved or rejected.
11. Rejected requests do not consume annual leave allowance or prevent future overlapping requests.

**Note:** Public holidays are not currently excluded from the working-day calculation.

## 3. Project Structure

```text
leave-management/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/crowninteractive/leavemanagement/
│   │   │       ├── config/
│   │   │       │   └── OpenApiConfig.java
│   │   │       │
│   │   │       ├── controller/
│   │   │       │   └── LeaveRequestController.java
│   │   │       │
│   │   │       ├── dto/
│   │   │       │   ├── CreateLeaveRequestDto.java
│   │   │       │   ├── LeaveDecisionDto.java
│   │   │       │   ├── LeaveResponseDto.java
│   │   │       │   └── PageResponseDto.java
│   │   │       │
│   │   │       ├── entity/
│   │   │       │   ├── Employee.java
│   │   │       │   ├── LeaveRequest.java
│   │   │       │   └── LeaveStatus.java
│   │   │       │
│   │   │       ├── exception/
│   │   │       │   ├── ApiError.java
│   │   │       │   ├── BusinessRuleException.java
│   │   │       │   ├── GlobalExceptionHandler.java
│   │   │       │   └── ResourceNotFoundException.java
│   │   │       │
│   │   │       ├── repository/
│   │   │       │   ├── EmployeeRepository.java
│   │   │       │   └── LeaveRequestRepository.java
│   │   │       │
│   │   │       ├── service/
│   │   │       │   ├── LeaveCalculationService.java
│   │   │       │   └── LeaveRequestService.java
│   │   │       │
│   │   │       └── LeaveManagementApplication.java
│   │   │
│   │   └── resources/
│   │       ├── db/
│   │       │   └── migration/
│   │       │       ├── V1__create_leave_tables.sql
│   │       │       └── V2__insert_sample_employees.sql
│   │       │
│   │       └── application.properties
│   │
│   └── test/
│       └── java/
│           └── com/crowninteractive/leavemanagement/
│               └── LeaveRequestIntegrationTest.java
│
├── docker-compose.yml
├── Dockerfile
├── mvnw
├── pom.xml
└── README.md
```

## 4. Prerequisites

Before running the application, ensure you have:

- Java Development Kit (JDK) 17.
- Maven 3.9+ or the included Maven Wrapper.
- Docker and Docker Compose.
- Git (optional).

Verify your Java installation:

```bash
java -version
```

Verify Maven:

```bash
./mvnw -version
```

Both should use Java 17.

## 5. Getting Started

### Clone the repository

```bash
git clone <YOUR_GITHUB_REPOSITORY_URL>
cd leave-management
```

### Start PostgreSQL

The project uses Docker Compose to run PostgreSQL.

```bash
docker compose up -d
```

Check whether the database container is running:

```bash
docker ps
```

Check the database logs:

```bash
docker logs leave-management-db
```

### Configure the application

The application uses the following environment variables:

| Variable | Default value |
|---|---|
| DB_URL | jdbc:postgresql://localhost:5432/leave_management |
| DB_USERNAME | leave_user |
| DB_PASSWORD | leave_password |

Example `application.properties` configuration:

```properties
spring.application.name=leave-management

server.port=8088

spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/leave_management}
spring.datasource.username=${DB_USERNAME:leave_user}
spring.datasource.password=${DB_PASSWORD:leave_password}
spring.datasource.driver-class-name=org.postgresql.Driver

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=true
spring.jpa.open-in-view=false

spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration

springdoc.api-docs.path=/api-docs
springdoc.swagger-ui.path=/swagger-ui.html

management.endpoints.web.exposure.include=health,info
```

Adjust the port if your application uses a different value.

### Run the application

```bash
./mvnw spring-boot:run
```

Flyway automatically executes pending database migrations when the application starts.

The API will be available at:

```text
http://localhost:8088
```

## 6. Database Migrations

Flyway manages the database schema and initial sample data.

### V1 - Create database tables

Creates:

- `employees`
- `leave_requests`

The tables include primary keys, foreign keys, validation constraints, and indexes.

### V2 - Insert sample employees

Inserts three sample employees:

| First name | Last name | Email | Annual allowance |
|---|---|---|---:|
| John | Kamau | john.kamau@example.com | 20 |
| Mary | Wanjiku | mary.wanjiku@example.com | 20 |
| Peter | Otieno | peter.otieno@example.com | 20 |

Employee IDs are generated by PostgreSQL.

To inspect the records:

```bash
docker exec -it leave-management-db \
psql -U leave_user -d leave_management
```

Then execute:

```sql
SELECT * FROM employees;
```

Exit PostgreSQL:

```sql
\q
```

## 7. REST API Endpoints

Base URL:

```text
http://localhost:8088/api/v1/leave-requests
```

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/leave-requests` | Submit a leave request |
| GET | `/api/v1/leave-requests/{id}` | Retrieve a leave request |
| PATCH | `/api/v1/leave-requests/{id}/decision` | Approve or reject a request |
| GET | `/api/v1/leave-requests?employeeId={id}` | Retrieve employee leave requests |

### 7.1 Submit a leave request

**POST** `/api/v1/leave-requests`

Request:

```json
{
  "employeeId": 1,
  "startDate": "2027-01-11",
  "endDate": "2027-01-15",
  "reason": "Annual vacation"
}
```

Successful response: `201 Created`

```json
{
  "id": 1,
  "employeeId": 1,
  "employeeName": "John Kamau",
  "startDate": "2027-01-11",
  "endDate": "2027-01-15",
  "totalDays": 5,
  "reason": "Annual vacation",
  "status": "PENDING",
  "decisionComment": null
}
```

The response also includes creation and decision timestamps if configured in the response DTO.

### 7.2 Retrieve a leave request

**GET** `/api/v1/leave-requests/{id}`

Example:

```http
GET /api/v1/leave-requests/1
```

Successful response: `200 OK`.

If the requested leave record does not exist, the API returns `404 Not Found`.

### 7.3 Approve or reject a leave request

**PATCH** `/api/v1/leave-requests/{id}/decision`

Approve a request:

```json
{
  "decision": "APPROVED",
  "managerComment": "Approved by manager"
}
```

Reject a request:

```json
{
  "decision": "REJECTED",
  "managerComment": "Insufficient team coverage"
}
```

Successful response: `200 OK`.

Only `APPROVED` and `REJECTED` are valid decisions. A request that has already been decided cannot be decided again.

### 7.4 Retrieve employee leave requests

**GET** `/api/v1/leave-requests?employeeId=1&page=0&size=10`

Query parameters:

| Parameter | Description | Default |
|---|---|---|
| employeeId | Employee identifier | Required |
| page | Zero-based page number | 0 |
| size | Number of records per page | 10 |

Example:

```http
GET /api/v1/leave-requests?employeeId=1&page=0&size=10
```

The response includes the records and pagination metadata, such as:

- `content`
- `page`
- `size`
- `totalElements`
- `totalPages`
- `first`
- `last`

## 8. API Documentation

The project uses Springdoc OpenAPI to generate interactive API documentation.

After starting the application, open:

```text
http://localhost:8088/swagger-ui.html
```

OpenAPI JSON:

```text
http://localhost:8088/api-docs
```

You can use Swagger UI to inspect the endpoints, submit requests, and view API responses.

## 9. Running Tests

The project uses JUnit 5 and Testcontainers for integration testing.

The integration tests:

- Start a temporary PostgreSQL container.
- Apply Flyway migrations.
- Insert test employees.
- Exercise the REST API.
- Verify database-backed business rules.

Ensure Docker is running, then execute:

```bash
./mvnw test
```

To run a specific test class:

```bash
./mvnw -Dtest=LeaveRequestIntegrationTest test
```

To generate a test coverage report, first add a JaCoCo Maven plugin configuration, then run:

```bash
./mvnw verify
```

Test reports are generated under:

```text
target/surefire-reports/
```

## 10. Health Check

The application exposes a Spring Boot Actuator health endpoint.

```http
GET http://localhost:8088/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

The health endpoint can also report database connectivity when the database health indicator is enabled.

## 11. Error Handling

The application uses a centralized exception handler to return consistent API errors.

Common HTTP status codes:

| Status | Meaning |
|---|---|
| 200 | Request successful |
| 201 | Resource created |
| 400 | Invalid input or business rule violation |
| 404 | Requested resource not found |
| 500 | Unexpected server error |

Examples of errors include:

- Invalid date ranges.
- Past leave dates.
- Insufficient annual leave balance.
- Overlapping leave requests.
- Attempting to decide an already-decided request.
- Requesting a leave record that does not exist.

## 12. Concurrency and Data Integrity

The application uses database transactions to protect leave-request operations.

Employee records are locked when creating leave requests so that simultaneous submissions for the same employee cannot independently consume the same remaining leave balance.

The leave request entity also uses optimistic versioning through JPA's `@Version` field.

Database constraints and foreign keys provide additional protection for data integrity.

## 13. Design Overview

The application follows a layered architecture:

**Controller layer**

Receives HTTP requests, validates input, and returns HTTP responses.

**Service layer**

Contains business rules, leave calculations, annual balance checks, overlap checks, and decision processing.

**Repository layer**

Handles database operations using Spring Data JPA.

**Entity layer**

Represents employees, leave requests, and leave statuses.

**DTO layer**

Controls the data accepted from clients and returned by the API.

**Exception layer**

Centralizes application error handling.

## 14. Future Improvements

Potential enhancements include:

- Authentication and role-based authorization for employees and managers.
- Manager-specific approval permissions.
- Public holiday calendar integration.
- Email notifications when leave requests are submitted or decided.
- Leave cancellation and amendment workflows.
- Audit logging for approval decisions.
- Configurable leave policies and allowance types.
- Additional performance and concurrency tests.
- CI/CD integration using GitHub Actions.

## 15. License

This project was developed as a technical assessment demonstrating REST API development, relational database integration, business-rule validation, and automated testing using Java and Spring Boot.
