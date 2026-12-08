package com.crowninteractive.leavemanagement.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.flyway.enabled=true",
                "spring.jpa.hibernate.ddl-auto=validate"
        }
)
class LeaveRequestIntegrationTest {

    // @ServiceConnection wires spring.datasource.* automatically
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("leave_management_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Jackson 3 mapper. If no bean is found in your setup, replace with:
    // private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired
    private ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    private Long employeeId;

    private String baseUrl() {
        return "http://localhost:" + port + "/api/v1/leave-requests";
    }

    @BeforeEach
    void setUp() {
        // Child table first so the foreign key doesn't block the delete
        jdbcTemplate.update("DELETE FROM leave_requests");
        jdbcTemplate.update("DELETE FROM employees");

        employeeId = jdbcTemplate.queryForObject("""
                INSERT INTO employees
                    (first_name, last_name, email, annual_leave_allowance)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                "Test",
                "Employee",
                "test.employee@example.com",
                20
        );
    }


    // Create / read

    @Test
    void shouldCreateLeaveRequestSuccessfully() throws Exception {
        LocalDate start = nextWorkingDay();
        LocalDate end = addWorkingDays(start, 4);

        ResponseEntity<String> response =
                createLeaveRequest(start, end, "Annual vacation");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());

        JsonNode body = objectMapper.readTree(response.getBody());

        assertNotNull(body.get("id"));
        assertEquals(employeeId, body.get("employeeId").asLong());
        assertEquals(5, body.get("totalDays").asInt());
        assertEquals("PENDING", body.get("status").asText());
    }

    @Test
    void shouldRetrieveLeaveRequestById() throws Exception {
        LocalDate start = nextWorkingDay();

        ResponseEntity<String> created =
                createLeaveRequest(start, start, "Personal leave");

        long requestId = idOf(created);

        ResponseEntity<String> response = restTemplate.getForEntity(
                baseUrl() + "/" + requestId,
                String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());

        JsonNode body = objectMapper.readTree(response.getBody());

        assertEquals(requestId, body.get("id").asLong());
        assertEquals("PENDING", body.get("status").asText());
    }

    @Test
    void shouldListLeaveRequestsWithPagination() throws Exception {
        LocalDate start = nextWorkingDay();

        createLeaveRequest(start, start, "First request");

        LocalDate secondDate = addWorkingDays(start, 2);
        createLeaveRequest(secondDate, secondDate, "Second request");

        ResponseEntity<String> response = restTemplate.getForEntity(
                baseUrl() + "?employeeId=" + employeeId + "&page=0&size=10",
                String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());

        JsonNode body = objectMapper.readTree(response.getBody());

        assertEquals(2, body.get("totalElements").asInt());
        assertEquals(2, body.get("content").size());
    }

    // Validation

    @Test
    void shouldRejectStartDateAfterEndDate() {
        LocalDate start = nextWorkingDay();

        ResponseEntity<String> response = createLeaveRequest(
                start.plusDays(5), start, "Invalid date range"
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void shouldRejectPastLeaveDates() {
        LocalDate yesterday = LocalDate.now().minusDays(1);

        ResponseEntity<String> response = createLeaveRequest(
                yesterday, yesterday, "Past leave"
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void shouldRejectWeekendOnlyLeaveRequest() {
        LocalDate saturday = nextSaturday();
        LocalDate sunday = saturday.plusDays(1);

        ResponseEntity<String> response = createLeaveRequest(
                saturday, sunday, "Weekend leave"
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void shouldPreventOverlappingPendingRequests() {
        LocalDate start = nextWorkingDay();
        LocalDate end = addWorkingDays(start, 2);

        ResponseEntity<String> first =
                createLeaveRequest(start, end, "First request");

        // Starts on the last day of the first request, so it always overlaps
        ResponseEntity<String> second =
                createLeaveRequest(end, addWorkingDays(end, 2), "Overlapping request");

        assertEquals(HttpStatus.CREATED, first.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, second.getStatusCode());
    }

    @Test
    void shouldNotExceedAnnualLeaveAllowance() {
        jdbcTemplate.update(
                "UPDATE employees SET annual_leave_allowance = 5 WHERE id = ?",
                employeeId
        );

        LocalDate start = nextWorkingDay();
        LocalDate fifthWorkingDay = addWorkingDays(start, 4);

        ResponseEntity<String> first = createLeaveRequest(
                start, fifthWorkingDay, "Five days of leave"
        );

        assertEquals(HttpStatus.CREATED, first.getStatusCode());

        LocalDate additionalDay = addWorkingDays(start, 5);

        ResponseEntity<String> second = createLeaveRequest(
                additionalDay, additionalDay, "Additional day"
        );

        assertEquals(HttpStatus.BAD_REQUEST, second.getStatusCode());
    }

    // Decisions

    @Test
    void shouldApprovePendingLeaveRequest() throws Exception {
        LocalDate start = nextWorkingDay();

        ResponseEntity<String> created =
                createLeaveRequest(start, start, "Annual leave");

        ResponseEntity<String> decision =
                makeDecision(idOf(created), "APPROVED", "Approved by manager");

        assertEquals(HttpStatus.OK, decision.getStatusCode());

        JsonNode body = objectMapper.readTree(decision.getBody());

        assertEquals("APPROVED", body.get("status").asText());
    }

    @Test
    void shouldRejectPendingLeaveRequest() throws Exception {
        LocalDate start = nextWorkingDay();

        ResponseEntity<String> created =
                createLeaveRequest(start, start, "Personal leave");

        ResponseEntity<String> decision = makeDecision(
                idOf(created),
                "REJECTED",
                "Insufficient team coverage"
        );

        assertEquals(HttpStatus.OK, decision.getStatusCode());

        JsonNode body = objectMapper.readTree(decision.getBody());

        assertEquals("REJECTED", body.get("status").asText());
    }

    @Test
    void shouldNotAllowSecondDecisionOnAlreadyDecidedRequest() throws Exception {
        LocalDate start = nextWorkingDay();

        ResponseEntity<String> created =
                createLeaveRequest(start, start, "Annual leave");

        long requestId = idOf(created);

        makeDecision(requestId, "APPROVED", "Approved");

        ResponseEntity<String> secondDecision =
                makeDecision(requestId, "REJECTED", "Changed decision");

        assertEquals(HttpStatus.BAD_REQUEST, secondDecision.getStatusCode());
    }

    @Test
    void shouldAllowNewRequestAfterPreviousRequestIsRejected() throws Exception {
        LocalDate start = nextWorkingDay();
        LocalDate end = addWorkingDays(start, 2);

        ResponseEntity<String> created =
                createLeaveRequest(start, end, "First request");

        makeDecision(idOf(created), "REJECTED", "Rejected");

        ResponseEntity<String> second =
                createLeaveRequest(start, end, "Replacement request");

        assertEquals(HttpStatus.CREATED, second.getStatusCode());
    }

    // Helpers

    private long idOf(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("id").asLong();
    }

    private ResponseEntity<String> createLeaveRequest(
            LocalDate startDate,
            LocalDate endDate,
            String reason
    ) {
        Map<String, Object> request = Map.of(
                "employeeId", employeeId,
                "startDate", startDate.toString(),
                "endDate", endDate.toString(),
                "reason", reason
        );

        return restTemplate.postForEntity(baseUrl(), request, String.class);
    }

    private ResponseEntity<String> makeDecision(
            long requestId,
            String decision,
            String comment
    ) {
        Map<String, Object> request = Map.of(
                "decision", decision,
                "managerComment", comment
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);

        return restTemplate.exchange(
                baseUrl() + "/" + requestId + "/decision",
                HttpMethod.PATCH,
                entity,
                String.class
        );
    }

    /** First weekday on or after tomorrow + 1 year (year added first so the result is never a weekend). */
    private LocalDate nextWorkingDay() {
        LocalDate date = LocalDate.now().plusYears(1).plusDays(1);

        while (isWeekend(date)) {
            date = date.plusDays(1);
        }

        return date;
    }

    private LocalDate addWorkingDays(LocalDate date, int days) {
        LocalDate result = date;
        int added = 0;

        while (added < days) {
            result = result.plusDays(1);

            if (!isWeekend(result)) {
                added++;
            }
        }

        return result;
    }

    private LocalDate nextSaturday() {
        LocalDate date = LocalDate.now().plusYears(1);

        while (date.getDayOfWeek() != DayOfWeek.SATURDAY) {
            date = date.plusDays(1);
        }

        return date;
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY
                || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}