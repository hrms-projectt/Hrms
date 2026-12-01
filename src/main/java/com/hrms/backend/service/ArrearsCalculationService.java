package com.hrms.backend.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;

@Service
public class ArrearsCalculationService {

    /**
     * Calculates arrears when a salary revision occurs mid-month.
     * Example (V-29): Raise effective on the 15th -> calculates difference for the first 14 days.
     */
    public BigDecimal calculateMidMonthArrears(
            YearMonth payrollMonth,
            LocalDate revisionEffectiveDate,
            BigDecimal oldMonthlyGross,
            BigDecimal newMonthlyGross
    ) {
        if (revisionEffectiveDate == null || oldMonthlyGross == null || newMonthlyGross == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // Only applies if the revision took effect inside this payroll month after day 1
        if (!YearMonth.from(revisionEffectiveDate).equals(payrollMonth) || revisionEffectiveDate.getDayOfMonth() <= 1) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal monthlyDiff = newMonthlyGross.subtract(oldMonthlyGross);
        if (monthlyDiff.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        int daysInMonth = payrollMonth.lengthOfMonth();
        int arrearsDays = revisionEffectiveDate.getDayOfMonth() - 1;

        return monthlyDiff
                .multiply(BigDecimal.valueOf(arrearsDays))
                .divide(BigDecimal.valueOf(daysInMonth), 2, RoundingMode.HALF_UP);
    }
}