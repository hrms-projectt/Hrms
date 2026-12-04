package com.hrms.backend.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrms.backend.entity.JobOpening;
import com.hrms.backend.repository.JobOpeningRepository;

@RestController
@RequestMapping("/api/v1/recruitment")
@CrossOrigin(originPatterns = "*")
public class RecruitmentController {

    @Autowired
    private JobOpeningRepository jobOpeningRepository;

    @PostMapping("/job-openings")
    public ResponseEntity<JobOpening> createJobOpening(@RequestBody JobOpening jobOpening) {
        return ResponseEntity.ok(jobOpeningRepository.save(jobOpening));
    }

    @GetMapping("/job-openings")
    public ResponseEntity<List<JobOpening>> getOpenJobs() {
        return ResponseEntity.ok(jobOpeningRepository.findAll());
    }
}