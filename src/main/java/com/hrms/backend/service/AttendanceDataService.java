
package com.hrms.backend.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.hrms.backend.entity.Attendance;
import com.hrms.backend.entity.Employee;
import com.hrms.backend.repository.AttendanceRepository;
import com.hrms.backend.repository.EmployeeRepository;

@Service
public class AttendanceDataService {

    private final AttendanceRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;

    public AttendanceDataService(
            AttendanceRepository attendanceRepository,
            EmployeeRepository employeeRepository) {
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
    }

    public Map<Long, Double> getPresentDaysForAllEmployees(YearMonth month) {

        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();

        Map<Long, Double> presentDays = new HashMap<>();

        for (Employee employee : employeeRepository.findAll()) {
            presentDays.put(employee.getId(), 0.0);
        }

        for (Attendance attendance :
                attendanceRepository.findByAttendanceDateBetween(monthStart, monthEnd)) {

            Long employeeId = attendance.getEmployee().getId();
            String status = attendance.getStatus();

            if ("PRESENT".equalsIgnoreCase(status)
                    || "LATE".equalsIgnoreCase(status)) {

                presentDays.merge(employeeId, 1.0, Double::sum);

            } else if ("HALF_DAY".equalsIgnoreCase(status)) {

                presentDays.merge(employeeId, 0.5, Double::sum);
            }
        }

        return presentDays;
    }

    public Map<Long, Set<LocalDate>> getAbsentDatesForAllEmployees(YearMonth month) {

        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();

        Map<Long, Set<LocalDate>> absentDates = new HashMap<>();

        for (Attendance attendance :
                attendanceRepository.findByAttendanceDateBetween(monthStart, monthEnd)) {

            if ("ABSENT".equalsIgnoreCase(attendance.getStatus())) {

                Long employeeId = attendance.getEmployee().getId();

                absentDates.computeIfAbsent(employeeId, id -> new HashSet<>())
                        .add(attendance.getAttendanceDate());
            }
        }

        return absentDates;
    }
}
