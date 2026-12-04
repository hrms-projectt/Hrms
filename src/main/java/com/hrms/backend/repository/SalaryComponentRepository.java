package com.hrms.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.hrms.backend.entity.SalaryComponent;

@Repository
public interface SalaryComponentRepository extends JpaRepository<SalaryComponent, Long> {
    boolean existsByNameIgnoreCase(String name);
}