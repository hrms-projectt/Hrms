package com.hrms.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.entity.Document;

public interface DocumentRepository extends JpaRepository<Document, Long> {
}