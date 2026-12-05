
package com.hrms.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import org.springframework.http.MediaType;

import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:hrms-v29-arrears;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.data.redis.repositories.enabled=false"
})

@AutoConfigureMockMvc(addFilters = false)

class ArrearsCalculationIntegrationTest {

    @Autowired

    private MockMvc mockMvc;

    @Test

    void calculateMidMonthSalaryRaiseArrears() throws Exception {

        String request = """
                {
                    "payrollMonth": "2026-11",
                    "revisionEffectiveDate": "2026-11-15",
                    "oldMonthlyGross": "30000",
                    "newMonthlyGross": "36000"
                }
                """;

        mockMvc.perform(post("/api/v1/payroll/calculate-arrears")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.payrollMonth").value("2026-11"))

                .andExpect(jsonPath("$.revisionEffectiveDate").value("2026-11-15"))

                .andExpect(jsonPath("$.arrearsAmount").value(2800.00));

    }

}
