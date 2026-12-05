package com.hrms.backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.hrms.backend.entity.LeavePolicy;

@Repository
public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, Long> {
    boolean existsByLeaveTypeIgnoreCase(String leaveType);
    boolean existsByLeaveTypeIgnoreCaseAndIdNot(String leaveType, Long id);
    Optional<LeavePolicy> findByLeaveTypeIgnoreCase(String leaveType);
}