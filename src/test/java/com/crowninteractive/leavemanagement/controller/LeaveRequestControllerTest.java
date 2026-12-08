package com.crowninteractive.leavemanagement.controller;

import com.crowninteractive.leavemanagement.dto.CreateLeaveRequestDto;
import com.crowninteractive.leavemanagement.dto.LeaveDecisionDto;
import com.crowninteractive.leavemanagement.dto.LeaveResponseDto;
import com.crowninteractive.leavemanagement.dto.PageResponseDto;
import com.crowninteractive.leavemanagement.entity.LeaveStatus;
import com.crowninteractive.leavemanagement.service.LeaveRequestService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LeaveRequestController.class)
class LeaveRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LeaveRequestService leaveRequestService;

    @Test
    void shouldCreateLeaveRequest() throws Exception {
        CreateLeaveRequestDto request = new CreateLeaveRequestDto(
                1L,
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 15),
                "Annual vacation"
        );

        LeaveResponseDto response = sampleResponse();

        when(leaveRequestService.createLeaveRequest(any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/leave-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.employeeId").value(1))
                .andExpect(jsonPath("$.totalDays").value(5))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(leaveRequestService).createLeaveRequest(any());
    }

    @Test
    void shouldRejectInvalidCreateRequest() throws Exception {
        String invalidRequest = """
                {
                    "employeeId": null,
                    "startDate": null,
                    "endDate": null,
                    "reason": ""
                }
                """;

        mockMvc.perform(post("/api/v1/leave-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(leaveRequestService);
    }

    @Test
    void shouldGetLeaveRequestById() throws Exception {
        when(leaveRequestService.getLeaveRequest(1L))
                .thenReturn(sampleResponse());

        mockMvc.perform(get("/api/v1/leave-requests/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.employeeId").value(1));

        verify(leaveRequestService).getLeaveRequest(1L);
    }

    @Test
    void shouldReturn404WhenLeaveRequestDoesNotExist() throws Exception {
        when(leaveRequestService.getLeaveRequest(999L))
                .thenThrow(new com.crowninteractive.leavemanagement.exception.ResourceNotFoundException(
                        "Leave request not found"
                ));

        mockMvc.perform(get("/api/v1/leave-requests/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldMakeLeaveDecision() throws Exception {
        String decisionRequest = """
                {
                    "decision": "APPROVED",
                    "managerComment": "Approved by manager"
                }
                """;

        when(leaveRequestService.decideLeaveRequest(eq(1L), any()))
                .thenReturn(sampleApprovedResponse());

        mockMvc.perform(patch("/api/v1/leave-requests/1/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(decisionRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(leaveRequestService).decideLeaveRequest(eq(1L), any());
    }

    @Test
    void shouldRejectInvalidDecisionRequest() throws Exception {
        String invalidRequest = """
                {
                    "decision": null,
                    "managerComment": "Test"
                }
                """;

        mockMvc.perform(patch("/api/v1/leave-requests/1/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(leaveRequestService);
    }

    @Test
    void shouldListEmployeeLeaveRequests() throws Exception {
        PageResponseDto<LeaveResponseDto> page =
                new PageResponseDto<>(
                        List.of(sampleResponse()),
                        0,
                        10,
                        1,
                        1,
                        true,
                        true
                );

        when(leaveRequestService.getEmployeeLeaveRequests(
                eq(1L), any()
        )).thenReturn(page);

        mockMvc.perform(get("/api/v1/leave-requests")
                        .param("employeeId", "1")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1));

        verify(leaveRequestService).getEmployeeLeaveRequests(
                eq(1L), any()
        );
    }

    private LeaveResponseDto sampleResponse() {
        return new LeaveResponseDto(
                1L,
                1L,
                "John Kamau",
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 15),
                5,
                "Annual vacation",
                LeaveStatus.PENDING,
                null,
                LocalDateTime.now(),
                null
        );
    }

    private LeaveResponseDto sampleApprovedResponse() {
        return new LeaveResponseDto(
                1L,
                1L,
                "John Kamau",
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 15),
                5,
                "Annual vacation",
                LeaveStatus.APPROVED,
                "Approved by manager",
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }
}
