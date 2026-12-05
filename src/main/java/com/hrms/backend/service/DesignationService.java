package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.entity.Designation;

public interface DesignationService {
    Designation saveDesignation(Designation designation);
    List<Designation> getAllDesignations();
}