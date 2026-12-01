
package com.hrms.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SalaryCalculationServiceTest {

    private SalaryCalculationService service;

    @BeforeEach
    void setUp() {
        service = new SalaryCalculationService();
    }

    // PF Test 1: Standard
    @Test
    void testPFStandard() {
        assertEquals(1200.0, service.calculatePF(10000), 0.001);
    }

    // PF Test 2: Ceiling Limit
    @Test
    void testPFCeilingLimit() {
        assertEquals(1800.0, service.calculatePF(20000), 0.001);
    }

    // PF Test 3: Zero Basic
    @Test
    void testPFZeroBasic() {
        assertEquals(0.0, service.calculatePF(0), 0.001);
    }

    // ESI Test 4: Below Threshold
    @Test
    void testESIBelowThreshold() {
        assertEquals(350.0, service.calculateESI(20000), 0.001);
    }

    // ESI Test 5: Above Threshold
    @Test
    void testESIAboveThreshold() {
        assertEquals(0.0, service.calculateESI(22000), 0.001);
    }
}
