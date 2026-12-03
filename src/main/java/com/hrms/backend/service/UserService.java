package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.dto.UserCreationDto;
import com.hrms.backend.entity.Role;
import com.hrms.backend.entity.User;

public interface UserService {
    User saveUser(User user);
    List<User> getAllUsers();
    List<Role> getAllRoles();
    User createUserWithRole(UserCreationDto dto);
}