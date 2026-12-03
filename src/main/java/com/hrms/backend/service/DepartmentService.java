package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.entity.Department;

public interface DepartmentService {
    Department saveDepartment(Department department);
    List<Department> getAllDepartments();
}