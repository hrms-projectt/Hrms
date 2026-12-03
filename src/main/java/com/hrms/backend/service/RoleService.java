package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.entity.Role;

public interface RoleService {
    Role saveRole(Role role);
    List<Role> getAllRoles();
}