package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.entity.Employee;

public interface EmployeeService {
    Employee saveEmployee(Employee employee);
    List<Employee> getAllEmployees();
}