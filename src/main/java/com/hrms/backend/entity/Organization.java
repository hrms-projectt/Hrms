
package com.hrms.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "organizations")
public class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Embedded
    private Address address;

    private String contactEmail;

    @Column(name = "logo_url")
    private String logoUrl;

    // V-27: Organization weekly-off configuration
    @Column(name = "weekly_off_days", length = 100)
    private String weeklyOffDays = "SATURDAY,SUNDAY";

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Address getAddress() {
        return address;
    }

    public void setAddress(Address address) {
        this.address = address;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }

    // V-27: Weekly-off getter and setter

    public String getWeeklyOffDays() {
        return weeklyOffDays;
    }

    public void setWeeklyOffDays(String weeklyOffDays) {
        this.weeklyOffDays = weeklyOffDays;
    }
}
