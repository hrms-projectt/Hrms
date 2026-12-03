package com.hrms.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.entity.Designation;


public interface DesignationRepository extends JpaRepository<Designation, Long> {
}