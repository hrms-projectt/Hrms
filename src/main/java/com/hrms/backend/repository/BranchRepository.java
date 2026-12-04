package com.hrms.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.entity.Branch;

public interface BranchRepository extends JpaRepository<Branch, Long> {
}