package com.hrms.backend.service;

import java.util.List;

import com.hrms.backend.entity.Organization;

public interface OrganizationService {
    Organization saveOrganization(Organization organization);
    List<Organization> getAllOrganizations();
    
    // These are the missing methods your controller needs!
    Organization updateOrganization(Long id, Organization orgDetails);
    void deleteOrganization(Long id);
}