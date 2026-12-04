
package com.hrms.backend.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.hrms.backend.config.StatutoryRulesDataSeeder;
import com.hrms.backend.repository.ProfessionalTaxSlabRepository;
import com.hrms.backend.repository.StatutoryConfigRepository;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:hrms-v31;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.flyway.enabled=false",
    "spring.data.redis.repositories.enabled=false"
})
class StatutoryRulesDataSeederTest {

    @Autowired
    private StatutoryConfigRepository configRepository;

    @Autowired
    private ProfessionalTaxSlabRepository ptSlabRepository;

    @Autowired
    private StatutoryRulesDataSeeder dataSeeder;

    @Test
    void testStatutoryConfigSeeding() {

        var currentConfig = configRepository
                .findEffectiveConfig(LocalDate.of(2026, 12, 2));

        assertTrue(currentConfig.isPresent());

        assertEquals(
                25000.00,
                currentConfig.get().getPfWageCeiling().doubleValue(),
                0.01
        );

        var historicalConfig = configRepository
                .findEffectiveConfig(LocalDate.of(2026, 6, 1));

        assertTrue(historicalConfig.isPresent());

        assertEquals(
                15000.00,
                historicalConfig.get().getPfWageCeiling().doubleValue(),
                0.01
        );
    }

    @Test
    void testProfessionalTaxSlabSeeding() {

        String[] states = {
            "Telangana",
            "Andhra Pradesh",
            "Maharashtra",
            "Karnataka",
            "Gujarat",
            "West Bengal",
            "Tamil Nadu"
        };

        for (String state : states) {

            var slabs = ptSlabRepository
                    .findByStateIgnoreCaseOrderByMinSalaryAsc(state);

            assertFalse(
                    slabs.isEmpty(),
                    "No professional tax slabs found for " + state
            );

            for (var slab : slabs) {
                assertNotNull(slab.getEffectiveFrom());
                assertNull(slab.getEffectiveTo());
            }
        }
    }

    @Test
    void testSeederIdempotency() throws Exception {

        long configCountBefore = configRepository.count();
        long slabCountBefore = ptSlabRepository.count();

        // Run the seeder again
        dataSeeder.run();

        long configCountAfter = configRepository.count();
        long slabCountAfter = ptSlabRepository.count();

        assertEquals(
                configCountBefore,
                configCountAfter,
                "Duplicate statutory configurations were created"
        );

        assertEquals(
                slabCountBefore,
                slabCountAfter,
                "Duplicate professional tax slabs were created"
        );
    }
}
