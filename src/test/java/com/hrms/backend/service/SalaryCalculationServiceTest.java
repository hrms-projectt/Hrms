
package com.hrms.backend.service;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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

    // HALF_UP Test 6: 10.005
    @Test
    void testRoundHalfUpForTen() {
        assertEquals(
                10.01,
                service.calculateGrossSalary(10.005, 0, 0),
                0.001
        );
    }

    // HALF_UP Test 7: 50.025
    @Test
    void testRoundHalfUpForFifty() {
        assertEquals(
                50.03,
                service.calculateGrossSalary(50.025, 0, 0),
                0.001
        );
    }

    // Test 8: Round down below half
    @Test
    void testRoundDownBelowHalf() {
        assertEquals(
                100.00,
                service.calculateGrossSalary(100.004, 0, 0),
                0.001
        );
    }

    // Test 9: Round up above half
    @Test
    void testRoundUpAboveHalf() {
        assertEquals(
                101.00,
                service.calculateGrossSalary(100.999, 0, 0),
                0.001
        );
    }

    // V-36 Test 10: PF HALF_UP rounding
    @Test
    void testPFHalfUpRounding() {
        assertEquals(
                12.01,
                service.calculatePF(100.0416666667),
                0.001
        );
    }

    // V-36 Test 11: ESI HALF_UP rounding
    @Test
    void testESIHalfUpRounding() {
        assertEquals(
                17.51,
                service.calculateESI(1000.2857142858),
                0.001
        );
    }

    // V-36 Test 12: Gross salary with arrears HALF_UP rounding
    @Test
    void testGrossSalaryWithArrearsHalfUpRounding() {

        Map<String, Object> result =
                service.calculateSalaryBreakdownWithArrears(
                        100.00,
                        0.0,
                        0.0,
                        0.005,
                        0.0,
                        0,
                        26,
                        "Andhra Pradesh"
                );

        assertEquals(
                100.01,
                (Double) result.get("grossSalary"),
                0.001
        );
    }
}
