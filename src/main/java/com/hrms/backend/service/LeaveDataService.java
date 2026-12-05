
package com.hrms.backend.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.hrms.backend.entity.Employee;
import com.hrms.backend.entity.Holiday;
import com.hrms.backend.entity.LeaveRequest;
import com.hrms.backend.repository.EmployeeRepository;
import com.hrms.backend.repository.HolidayRepository;
import com.hrms.backend.repository.LeaveRequestRepository;

@Service
public class LeaveDataService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceDataService attendanceDataService;
    private final HolidayRepository holidayRepository;

    public LeaveDataService(
            LeaveRequestRepository leaveRequestRepository,
            EmployeeRepository employeeRepository,
            AttendanceDataService attendanceDataService,
            HolidayRepository holidayRepository) {

        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceDataService = attendanceDataService;
        this.holidayRepository = holidayRepository;
    }

    public Map<Long, Double> getApprovedLeavesForAllEmployees(YearMonth month) {

        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();

        Map<Long, Double> approvedLeaves = new HashMap<>();

        for (Employee employee : employeeRepository.findAll()) {
            approvedLeaves.put(employee.getId(), 0.0);
        }

        List<LeaveRequest> leaves =
                leaveRequestRepository
                        .findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                                "APPROVED", monthEnd, monthStart);

        for (LeaveRequest leave : leaves) {

            String leaveType = leave.getLeaveType();

            if (!"UNPAID".equalsIgnoreCase(leaveType)
                    && !"LOP".equalsIgnoreCase(leaveType)) {

                LocalDate overlapStart =
                        leave.getStartDate().isAfter(monthStart)
                                ? leave.getStartDate() : monthStart;

                LocalDate overlapEnd =
                        leave.getEndDate().isBefore(monthEnd)
                                ? leave.getEndDate() : monthEnd;

                double days = ChronoUnit.DAYS.between(
                        overlapStart, overlapEnd) + 1;

                approvedLeaves.merge(
                        leave.getEmployeeId(), days, Double::sum);
            }
        }

        return approvedLeaves;
    }

    public Map<Long, Double> getLopDaysForAllEmployees(YearMonth month) {

        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();

        Map<Long, Set<LocalDate>> lopDates = new HashMap<>();
        Map<Long, Employee> employeesById = new HashMap<>();

        List<Employee> employees = employeeRepository.findAll();

        for (Employee employee : employees) {
            lopDates.put(employee.getId(), new HashSet<>());
            employeesById.put(employee.getId(), employee);
        }

        // Collect absent attendance dates
        Map<Long, Set<LocalDate>> absentDates =
                attendanceDataService.getAbsentDatesForAllEmployees(month);

        for (Map.Entry<Long, Set<LocalDate>> entry : absentDates.entrySet()) {
            lopDates.computeIfAbsent(entry.getKey(), id -> new HashSet<>())
                    .addAll(entry.getValue());
        }

        // Collect approved unpaid and LOP leave dates
        List<LeaveRequest> leaves =
                leaveRequestRepository
                        .findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                                "APPROVED", monthEnd, monthStart);

        for (LeaveRequest leave : leaves) {

            String leaveType = leave.getLeaveType();

            if ("UNPAID".equalsIgnoreCase(leaveType)
                    || "LOP".equalsIgnoreCase(leaveType)) {

                LocalDate overlapStart =
                        leave.getStartDate().isAfter(monthStart)
                                ? leave.getStartDate() : monthStart;

                LocalDate overlapEnd =
                        leave.getEndDate().isBefore(monthEnd)
                                ? leave.getEndDate() : monthEnd;

                Set<LocalDate> employeeLopDates =
                        lopDates.computeIfAbsent(
                                leave.getEmployeeId(), id -> new HashSet<>());

                for (LocalDate date = overlapStart;
                        !date.isAfter(overlapEnd);
                        date = date.plusDays(1)) {

                    employeeLopDates.add(date);
                }
            }
        }

        // Exclude organization holidays and weekly offs
        for (Employee employee : employees) {

            Long employeeId = employee.getId();

            if (employee.getOrganization() == null) {
                continue;
            }

            Long organizationId = employee.getOrganization().getId();

            String weeklyOffConfig =
                    employee.getOrganization().getWeeklyOffDays();

            if (weeklyOffConfig == null || weeklyOffConfig.isBlank()) {
                weeklyOffConfig = "SATURDAY,SUNDAY";
            }

            Set<DayOfWeek> weeklyOffDays = new HashSet<>();

            for (String day : weeklyOffConfig.split(",")) {
                try {
                    weeklyOffDays.add(
                            DayOfWeek.valueOf(day.trim().toUpperCase()));
                } catch (IllegalArgumentException ignored) {
                    // Ignore invalid day names
                }
            }

            // Retrieve active holidays for this organization and month
            List<Holiday> holidays =
                    holidayRepository
                            .findByOrganization_IdAndHolidayDateBetweenAndActiveTrue(
                                    organizationId, monthStart, monthEnd);

            Set<LocalDate> holidayDates = new HashSet<>();

            for (Holiday holiday : holidays) {
                holidayDates.add(holiday.getHolidayDate());
            }

            Set<LocalDate> employeeLopDates = lopDates.get(employeeId);

            // Remove weekly offs and holidays from LOP dates
            employeeLopDates.removeIf(date ->
                    weeklyOffDays.contains(date.getDayOfWeek())
                            || holidayDates.contains(date));
        }

        // Calculate final LOP days
        Map<Long, Double> lopDays = new HashMap<>();

        for (Map.Entry<Long, Set<LocalDate>> entry : lopDates.entrySet()) {
            lopDays.put(entry.getKey(), (double) entry.getValue().size());
        }

        return lopDays;
    }
}
