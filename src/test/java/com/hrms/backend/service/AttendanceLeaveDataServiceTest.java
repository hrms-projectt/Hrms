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
import com.hrms.backend.entity.Holiday;
import com.hrms.backend.entity.LeaveRequest;
import com.hrms.backend.entity.Organization;
import com.hrms.backend.repository.AttendanceRepository;
import com.hrms.backend.repository.EmployeeRepository;
import com.hrms.backend.repository.HolidayRepository;
import com.hrms.backend.repository.LeaveRequestRepository;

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

        assertEquals(2.0, result.get(1L));
    }

    // Helper: Configure organization weekly offs
    private void configureOrganization() {

        Organization organization = mock(Organization.class);

        when(employee.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(1L);

        when(organization.getWeeklyOffDays())
                .thenReturn("SATURDAY,SUNDAY");
    }

    // Test 6: Saturday Absence Excluded From LOP
    @Test
    void testWeeklyOffExcludedFromLop() {

        configureOrganization();

        Attendance saturdayAbsent = mock(Attendance.class);

        when(saturdayAbsent.getEmployee()).thenReturn(employee);
        when(saturdayAbsent.getStatus()).thenReturn("ABSENT");
        when(saturdayAbsent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 7));

        Attendance mondayAbsent = mock(Attendance.class);

        when(mondayAbsent.getEmployee()).thenReturn(employee);
        when(mondayAbsent.getStatus()).thenReturn("ABSENT");
        when(mondayAbsent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 9));

        when(attendanceRepository.findByAttendanceDateBetween(
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(saturdayAbsent, mondayAbsent));

        when(holidayRepository
                .findByOrganization_IdAndHolidayDateBetweenAndActiveTrue(
                        1L,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of());

        Map<Long, Double> result =
                leaveService.getLopDaysForAllEmployees(
                        YearMonth.of(2026, 11));

        // Saturday is excluded; Monday is counted.
        assertEquals(1.0, result.get(1L));
    }

    // Test 7: Organization Holiday Excluded From LOP
    @Test
    void testOrganizationHolidayExcludedFromLop() {

        configureOrganization();

        Attendance holidayAbsent = mock(Attendance.class);

        when(holidayAbsent.getEmployee()).thenReturn(employee);
        when(holidayAbsent.getStatus()).thenReturn("ABSENT");
        when(holidayAbsent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 9));

        Attendance workingDayAbsent = mock(Attendance.class);

        when(workingDayAbsent.getEmployee()).thenReturn(employee);
        when(workingDayAbsent.getStatus()).thenReturn("ABSENT");
        when(workingDayAbsent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 10));

        when(attendanceRepository.findByAttendanceDateBetween(
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(holidayAbsent, workingDayAbsent));

        Holiday holiday = mock(Holiday.class);

        when(holiday.getHolidayDate())
                .thenReturn(LocalDate.of(2026, 11, 9));

        when(holidayRepository
                .findByOrganization_IdAndHolidayDateBetweenAndActiveTrue(
                        1L,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(holiday));

        Map<Long, Double> result =
                leaveService.getLopDaysForAllEmployees(
                        YearMonth.of(2026, 11));

        // November 9 is a holiday; November 10 is counted.
        assertEquals(1.0, result.get(1L));
    }

    // Test 8: Normal Working-Day Absence Counted As LOP
    @Test
    void testWorkingDayAbsenceCountedAsLop() {

        configureOrganization();

        Attendance absent = mock(Attendance.class);

        when(absent.getEmployee()).thenReturn(employee);
        when(absent.getStatus()).thenReturn("ABSENT");
        when(absent.getAttendanceDate())
                .thenReturn(LocalDate.of(2026, 11, 10));

        when(attendanceRepository.findByAttendanceDateBetween(
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(absent));

        when(holidayRepository
                .findByOrganization_IdAndHolidayDateBetweenAndActiveTrue(
                        1L,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of());

        Map<Long, Double> result =
                leaveService.getLopDaysForAllEmployees(
                        YearMonth.of(2026, 11));

        assertEquals(1.0, result.get(1L));
    }
}