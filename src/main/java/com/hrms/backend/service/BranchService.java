package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.entity.Branch;

public interface BranchService {
    Branch saveBranch(Branch branch);
    List<Branch> getAllBranches();
}