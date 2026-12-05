package com.hrms.backend.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hrms.backend.entity.ProfessionalTaxSlab;
import com.hrms.backend.entity.StatutoryConfig;
import com.hrms.backend.service.StatutoryConfigService;

@RestController
@RequestMapping("/api/v1/payroll")
public class StatutoryConfigController {

    private final StatutoryConfigService statutoryConfigService;

    public StatutoryConfigController(StatutoryConfigService statutoryConfigService) {
        this.statutoryConfigService = statutoryConfigService;
    }

    @GetMapping("/statutory-config")
    public ResponseEntity<StatutoryConfig> getStatutoryConfig(
            @RequestParam(required = false) LocalDate effectiveDate) {
        return ResponseEntity.ok(statutoryConfigService.getActiveConfig(effectiveDate));
    }

    @PutMapping("/statutory-config")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<StatutoryConfig> updateStatutoryConfig(@RequestBody StatutoryConfig config) {
        return ResponseEntity.ok(statutoryConfigService.saveConfig(config));
    }

    @GetMapping("/professional-tax-slabs")
    public ResponseEntity<List<ProfessionalTaxSlab>> getPtSlabs(
            @RequestParam(required = false) String state) {
        return ResponseEntity.ok(statutoryConfigService.getSlabsByState(state));
    }

    @PostMapping("/professional-tax-slabs")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ProfessionalTaxSlab> createPtSlab(@RequestBody ProfessionalTaxSlab slab) {
        return ResponseEntity.ok(statutoryConfigService.saveSlab(slab));
    }

    @PutMapping("/professional-tax-slabs/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ProfessionalTaxSlab> updatePtSlab(
            @PathVariable Long id,
            @RequestBody ProfessionalTaxSlab slab) {
        return ResponseEntity.ok(statutoryConfigService.updateSlab(id, slab));
    }

    @DeleteMapping("/professional-tax-slabs/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> deletePtSlab(@PathVariable Long id) {
        statutoryConfigService.deleteSlab(id);
        return ResponseEntity.ok().build();
    }
}