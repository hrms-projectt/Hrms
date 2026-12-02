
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

    // V-28 Test 6: HALF_UP rounding - 10.005
    @Test
    void testRoundHalfUpForTen() {
        assertEquals(10.01,
                service.calculateGrossSalary(10.005, 0, 0), 0.001);
    }

    // V-28 Test 7: HALF_UP rounding - 50.025
    @Test
    void testRoundHalfUpForFifty() {
        assertEquals(50.03,
                service.calculateGrossSalary(50.025, 0, 0), 0.001);
    }

    // V-28 Test 8: Round down when third decimal is below 5
    @Test
    void testRoundDownBelowHalf() {
        assertEquals(100.00,
                service.calculateGrossSalary(100.004, 0, 0), 0.001);
    }

    // V-28 Test 9: Round up when third decimal is above 5
    @Test
    void testRoundUpAboveHalf() {
        assertEquals(101.00,
                service.calculateGrossSalary(100.999, 0, 0), 0.001);
    }
}
