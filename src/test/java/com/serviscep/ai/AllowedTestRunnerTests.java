package com.serviscep.ai;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class AllowedTestRunnerTests {

    @Test
    void run_rejectsExecutionWhenDisabledEvenInDevelopmentProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");
        AllowedTestRunner runner = new AllowedTestRunner(
                environment, new SurefireReportReader(), false, 1);

        assertThrows(
                TestExecutionDisabledException.class,
                () -> runner.run(AllowedTestCatalog.require("customer-request-ownership"))
        );
    }

    @Test
    void run_rejectsExecutionOutsideDevelopmentAndTestProfiles() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        AllowedTestRunner runner = new AllowedTestRunner(
                environment, new SurefireReportReader(), true, 1);

        assertThrows(
                TestExecutionDisabledException.class,
                () -> runner.run(AllowedTestCatalog.require("customer-request-ownership"))
        );
    }
}
