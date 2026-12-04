
package com.hrms.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;

import org.springframework.stereotype.Service;

@Service
public class ArrearsCalculationService {

    /**
     * Calculates arrears when a salary revision occurs mid-month.
     * Example (V-29): Raise effective on the 15th -> calculates
     * the salary difference for the first 14 calendar days.
     */
    public BigDecimal calculateMidMonthArrears(
            YearMonth payrollMonth,
            LocalDate revisionEffectiveDate,
            BigDecimal oldMonthlyGross,
            BigDecimal newMonthlyGross
    ) {

        // Validate input parameters
        if (payrollMonth == null
                || revisionEffectiveDate == null
                || oldMonthlyGross == null
                || newMonthlyGross == null) {

            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // Revision must be within the payroll month and after day 1
        if (!YearMonth.from(revisionEffectiveDate).equals(payrollMonth)
                || revisionEffectiveDate.getDayOfMonth() <= 1) {

            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // Calculate the monthly salary difference
        BigDecimal monthlyDiff = newMonthlyGross.subtract(oldMonthlyGross);

        // Arrears apply only when the revised salary is higher
        if (monthlyDiff.compareTo(BigDecimal.ZERO) <= 0) {

            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // Calendar-day calculation (includes Saturdays and Sundays)
        int arrearsDays = revisionEffectiveDate.getDayOfMonth() - 1;

        // Total calendar days in the payroll month
        int totalDaysInMonth = payrollMonth.lengthOfMonth();

        // Calculate and round arrears to 2 decimal places
        return monthlyDiff
                .multiply(BigDecimal.valueOf(arrearsDays))
                .divide(
                        BigDecimal.valueOf(totalDaysInMonth),
                        2,
                        RoundingMode.HALF_UP
                );
    }
}
