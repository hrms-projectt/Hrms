
package com.hrms.backend.integration;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:hrms-v31-api;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.flyway.enabled=false",
    "spring.data.redis.repositories.enabled=false"
})
@AutoConfigureMockMvc(addFilters = false)
class StatutoryRulesApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testCurrentStatutoryConfig() throws Exception {

        mockMvc.perform(get("/api/v1/payroll/statutory-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pfWageCeiling").value(25000.00));
    }

    @Test
    void testHistoricalStatutoryConfig() throws Exception {

        mockMvc.perform(
                get("/api/v1/payroll/statutory-config")
                        .param("effectiveDate", "2026-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pfWageCeiling").value(15000.00));
    }

    @Test
    void testProfessionalTaxSlabsForAllStates() throws Exception {

        var result = mockMvc.perform(
                get("/api/v1/payroll/professional-tax-slabs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andReturn();

        String response = result.getResponse().getContentAsString();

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
            assertTrue(
                    response.contains("\"state\":\"" + state + "\""),
                    "Missing professional tax slabs for " + state
            );
        }
    }
}
