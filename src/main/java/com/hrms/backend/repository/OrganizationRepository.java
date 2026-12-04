package com.hrms.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.entity.Organization;


public interface OrganizationRepository extends JpaRepository<Organization, Long> {
}