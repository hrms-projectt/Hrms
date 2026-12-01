
package com.hrms.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.hrms.backend.entity.Attendance;
import com.hrms.backend.entity.Employee;
import com.hrms.backend.entity.LeaveRequest;

import com.hrms.backend.repository.AttendanceRepository;
import com.hrms.backend.repository.EmployeeRepository;
import com.hrms.backend.repository.LeaveRequestRepository;
import com.hrms.backend.repository.HolidayRepository;

class AttendanceLeaveDataServiceTest {

    private AttendanceRepository attendanceRepository;
    private EmployeeRepository employeeRepository;
    private LeaveRequestRepository leaveRequestRepository;
    private HolidayRepository holidayRepository;

    private AttendanceDataService attendanceService;
    private LeaveDataService leaveService;

    private Employee employee;

    @BeforeEach
    void setUp() {

        attendanceRepository = mock(AttendanceRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        leaveRequestRepository = mock(LeaveRequestRepository.class);
        holidayRepository = mock(HolidayRepository.class);

        attendanceService = new AttendanceDataService(
                attendanceRepository,
                employeeRepository
        );

        // V-27: Added HolidayRepository mock
        leaveService = new LeaveDataService(
                leaveRequestRepository,
                employeeRepository,
                attendanceService,
                holidayRepository
        );

        employee = mock(Employee.class);

        when(employee.getId()).thenReturn(1L);

        when(employeeRepository.findAll())
                .thenReturn(List.of(employee));
    }

    // Test 1: Present Days Calculation
    @Test
    void testPresentDaysCalculation() {

        Attendance present = mock(Attendance.class);
        when(present.getEmployee()).thenReturn(employee);
        when(present.getStatus()).thenReturn("PRESENT");

        Attendance late = mock(Attendance.class);
        when(late.getEmployee()).thenReturn(employee);
        when(late.getStatus()).thenReturn("LATE");

        Attendance halfDay = mock(Attendance.class);
        when(halfDay.getEmployee()).thenReturn(employee);
        when(halfDay.getStatus()).thenReturn("HALF_DAY");

        Attendance absent = mock(Attendance.class);
        when(absent.getEmployee()).thenReturn(employee);
        when(absent.getStatus()).thenReturn("ABSENT");

        when(attendanceRepository.findByAttendanceDateBetween(
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(present, late, halfDay, absent));

        Map<Long, Double> result =
                attendanceService.getPresentDaysForAllEmployees(
                        YearMonth.of(2026, 11));

        assertEquals(2.5, result.get(1L));
    }

    // Test 2: Absent Dates Calculation
    @Test
    void testAbsentDatesCalculation() {

        Attendance absent = mock(Attendance.class);

        when(absent.getEmployee()).thenReturn(employee);
        when(absent.getStatus()).thenReturn("ABSENT");

        when(absent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 5));

        when(attendanceRepository.findByAttendanceDateBetween(
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(absent));

        Map<Long, Set<LocalDate>> result =
                attendanceService.getAbsentDatesForAllEmployees(
                        YearMonth.of(2026, 11));

        assertTrue(result.get(1L).contains(
                LocalDate.of(2026, 11, 5)));
    }

    // Test 3: Approved Paid Leaves Calculation
    @Test
    void testApprovedPaidLeavesCalculation() {

        LeaveRequest paidLeave = mock(LeaveRequest.class);

        when(paidLeave.getLeaveType()).thenReturn("CASUAL");
        when(paidLeave.getEmployeeId()).thenReturn(1L);

        when(paidLeave.getStartDate())
                .thenReturn(LocalDate.of(2026, 11, 10));

        when(paidLeave.getEndDate())
                .thenReturn(LocalDate.of(2026, 11, 12));

        when(leaveRequestRepository
                .findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        "APPROVED",
                        LocalDate.of(2026, 11, 30),
                        LocalDate.of(2026, 11, 1)))
                .thenReturn(List.of(paidLeave));

        Map<Long, Double> result =
                leaveService.getApprovedLeavesForAllEmployees(
                        YearMonth.of(2026, 11));

        assertEquals(3.0, result.get(1L));
    }

    // Test 4: LOP Days Without Duplicate Dates
    @Test
    void testLopDaysWithoutDuplicateDates() {

        Attendance absent = mock(Attendance.class);

        when(absent.getEmployee()).thenReturn(employee);
        when(absent.getStatus()).thenReturn("ABSENT");

        when(absent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 5));

        when(attendanceRepository.findByAttendanceDateBetween(
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(absent));

        LeaveRequest unpaidLeave = mock(LeaveRequest.class);

        when(unpaidLeave.getLeaveType()).thenReturn("UNPAID");
        when(unpaidLeave.getEmployeeId()).thenReturn(1L);

        when(unpaidLeave.getStartDate())
                .thenReturn(LocalDate.of(2026, 11, 5));

        when(unpaidLeave.getEndDate())
                .thenReturn(LocalDate.of(2026, 11, 6));

        when(leaveRequestRepository
                .findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        "APPROVED",
                        LocalDate.of(2026, 11, 30),
                        LocalDate.of(2026, 11, 1)))
                .thenReturn(List.of(unpaidLeave));

        Map<Long, Double> result =
                leaveService.getLopDaysForAllEmployees(
                        YearMonth.of(2026, 11));

        // November 5 is counted only once.
        assertEquals(2.0, result.get(1L));
    }

    // Test 5: Cross-Month Approved Leave
    @Test
    void testCrossMonthApprovedLeave() {

        LeaveRequest leave = mock(LeaveRequest.class);

        when(leave.getLeaveType()).thenReturn("CASUAL");
        when(leave.getEmployeeId()).thenReturn(1L);

        when(leave.getStartDate())
                .thenReturn(LocalDate.of(2026, 10, 29));

        when(leave.getEndDate())
                .thenReturn(LocalDate.of(2026, 11, 2));

        when(leaveRequestRepository
                .findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        "APPROVED",
                        LocalDate.of(2026, 11, 30),
                        LocalDate.of(2026, 11, 1)))
                .thenReturn(List.of(leave));

        Map<Long, Double> result =
                leaveService.getApprovedLeavesForAllEmployees(
                        YearMonth.of(2026, 11));

        // Only November 1 and 2 belong to November.
        assertEquals(2.0, result.get(1L));
    }
}
