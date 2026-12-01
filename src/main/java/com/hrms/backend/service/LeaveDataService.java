
package com.hrms.backend.service;

import com.hrms.backend.entity.Employee;
import com.hrms.backend.entity.LeaveRequest;
import com.hrms.backend.repository.EmployeeRepository;
import com.hrms.backend.repository.LeaveRequestRepository;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class LeaveDataService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceDataService attendanceDataService;

    public LeaveDataService(
            LeaveRequestRepository leaveRequestRepository,
            EmployeeRepository employeeRepository,
            AttendanceDataService attendanceDataService) {

        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceDataService = attendanceDataService;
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

        for (Employee employee : employeeRepository.findAll()) {
            lopDates.put(employee.getId(), new HashSet<>());
        }

        Map<Long, Set<LocalDate>> absentDates =
                attendanceDataService.getAbsentDatesForAllEmployees(month);

        for (Map.Entry<Long, Set<LocalDate>> entry : absentDates.entrySet()) {
            lopDates.computeIfAbsent(entry.getKey(), id -> new HashSet<>())
                    .addAll(entry.getValue());
        }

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

        Map<Long, Double> lopDays = new HashMap<>();

        for (Map.Entry<Long, Set<LocalDate>> entry : lopDates.entrySet()) {
            lopDays.put(entry.getKey(), (double) entry.getValue().size());
        }

        return lopDays;
    }
}
