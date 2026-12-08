package com.crowninteractive.leavemanagement.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class LeaveRequestIntegrationTest {

    @Container
    @SuppressWarnings("resource")
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("leave_management_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long employeeId;

    @BeforeEach
    void setUp() {
        // Child table first: leave_requests references employees
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "leave_requests", "employees");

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

    @Test
    void shouldCreateLeaveRequestSuccessfully() {
        LocalDate start = nextWorkingDay();

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(start, addWorkingDays(start, 4),
                        "Annual vacation"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").exists()
                .jsonPath("$.employeeId").isEqualTo(employeeId)
                .jsonPath("$.totalDays").isEqualTo(5)
                .jsonPath("$.status").isEqualTo("PENDING");
    }

    @Test
    void shouldRetrieveLeaveRequestById() {
        LocalDate start = nextWorkingDay();

        long requestId = createRequestAndGetId(start, start, "Personal leave");

        restTestClient.get()
                .uri("/api/v1/leave-requests/{id}", requestId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(requestId)
                .jsonPath("$.status").isEqualTo("PENDING");
    }

    @Test
    void shouldReturnNotFoundForUnknownRequest() {
        restTestClient.get()
                .uri("/api/v1/leave-requests/999999")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void shouldListEmployeeRequestsWithPagination() {
        LocalDate start = nextWorkingDay();

        createRequestAndGetId(start, start, "First request");

        LocalDate secondDate = addWorkingDays(start, 2);
        createRequestAndGetId(secondDate, secondDate, "Second request");

        restTestClient.get()
                .uri("/api/v1/leave-requests?employeeId={id}&page=0&size=10",
                        employeeId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(2)
                .jsonPath("$.page").isEqualTo(0)
                .jsonPath("$.size").isEqualTo(10)
                .jsonPath("$.content.length()").isEqualTo(2);
    }

    @Test
    void shouldRejectRequestWhenStartDateIsAfterEndDate() {
        LocalDate start = nextWorkingDay();

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(start.plusDays(5), start, "Invalid dates"))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldRejectPastLeaveDates() {
        LocalDate yesterday = LocalDate.now().minusDays(1);

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(yesterday, yesterday, "Past leave"))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldRejectWeekendOnlyLeaveRequest() {
        LocalDate saturday = nextSaturday();
        LocalDate sunday = saturday.plusDays(1);

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(saturday, sunday, "Weekend leave"))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldPreventOverlappingPendingRequests() {
        LocalDate start = nextWorkingDay();
        LocalDate end = addWorkingDays(start, 2);

        createRequestAndGetId(start, end, "First request");

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(
                        start.plusDays(1),
                        end.plusDays(1),
                        "Overlapping request"
                ))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldApprovePendingRequest() {
        LocalDate start = nextWorkingDay();
        long requestId = createRequestAndGetId(start, start, "Annual leave");

        restTestClient.patch()
                .uri("/api/v1/leave-requests/{id}/decision", requestId)
                .body(decisionRequest("APPROVED", "Approved by manager"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("APPROVED");
    }

    @Test
    void shouldRejectPendingRequest() {
        LocalDate start = nextWorkingDay();
        long requestId = createRequestAndGetId(start, start, "Personal leave");

        restTestClient.patch()
                .uri("/api/v1/leave-requests/{id}/decision", requestId)
                .body(decisionRequest("REJECTED", "Insufficient team coverage"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("REJECTED");
    }

    @Test
    void shouldNotAllowSecondDecision() {
        LocalDate start = nextWorkingDay();
        long requestId = createRequestAndGetId(start, start, "Annual leave");

        restTestClient.patch()
                .uri("/api/v1/leave-requests/{id}/decision", requestId)
                .body(decisionRequest("APPROVED", "Approved"))
                .exchange()
                .expectStatus().isOk();

        restTestClient.patch()
                .uri("/api/v1/leave-requests/{id}/decision", requestId)
                .body(decisionRequest("REJECTED", "Changed decision"))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldAllowOverlappingRequestAfterPreviousRequestIsRejected() {
        LocalDate start = nextWorkingDay();
        LocalDate end = addWorkingDays(start, 2);

        long requestId = createRequestAndGetId(start, end, "First request");

        restTestClient.patch()
                .uri("/api/v1/leave-requests/{id}/decision", requestId)
                .body(decisionRequest("REJECTED", "Rejected"))
                .exchange()
                .expectStatus().isOk();

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(start, end, "Replacement request"))
                .exchange()
                .expectStatus().isCreated();
    }

    @Test
    void shouldEnforceAnnualLeaveAllowance() {
        jdbcTemplate.update(
                "UPDATE employees SET annual_leave_allowance = 5 WHERE id = ?",
                employeeId
        );

        LocalDate start = nextWorkingDay();
        LocalDate fifthWorkingDay = addWorkingDays(start, 4);

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(start, fifthWorkingDay, "Five days"))
                .exchange()
                .expectStatus().isCreated();

        LocalDate sixthWorkingDay = addWorkingDays(start, 5);

        restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(
                        sixthWorkingDay,
                        sixthWorkingDay,
                        "Additional day"
                ))
                .exchange()
                .expectStatus().isBadRequest();
    }

    private Map<String, Object> createRequest(
            LocalDate start,
            LocalDate end,
            String reason
    ) {
        return Map.of(
                "employeeId", employeeId,
                "startDate", start.toString(),
                "endDate", end.toString(),
                "reason", reason
        );
    }

    private Map<String, Object> decisionRequest(
            String decision,
            String comment
    ) {
        return Map.of(
                "decision", decision,
                "managerComment", comment
        );
    }

    private long createRequestAndGetId(
            LocalDate start,
            LocalDate end,
            String reason
    ) {
        Map<?, ?> body = restTestClient.post()
                .uri("/api/v1/leave-requests")
                .body(createRequest(start, end, reason))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody();

        // Jackson may deserialize small ids as Integer, so go through Number
        return ((Number) body.get("id")).longValue();
    }

    private LocalDate nextWorkingDay() {
        LocalDate date = LocalDate.now().plusYears(1).plusDays(1);

        while (date.getDayOfWeek() == DayOfWeek.SATURDAY
                || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            date = date.plusDays(1);
        }

        return date;
    }

    private LocalDate addWorkingDays(LocalDate date, int days) {
        LocalDate result = date;
        int added = 0;

        while (added < days) {
            result = result.plusDays(1);

            if (result.getDayOfWeek() != DayOfWeek.SATURDAY
                    && result.getDayOfWeek() != DayOfWeek.SUNDAY) {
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
}