package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Service.ProfitLossReportService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class FinancialReportsTest {

    @Autowired RegistrationService registrationService;
    @Autowired ProfitLossReportService profitLossReportService;
    @Autowired JwtService jwtService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        UserContext.clear();
    }

    private record Owner(String tenantId, String userId) {}

    private Owner registerBusiness() {
        RegisterDto dto = new RegisterDto();
        dto.setEmail("finance-owner-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("Finance Owner");
        dto.setBusinessName("Finance Shop " + UUID.randomUUID());

        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token), jwtService.extractUserId(token));
    }

    @Test
    void financialReportQueriesExecuteWithoutError() {
        Owner owner = registerBusiness();

        UserContext.setUserId(owner.userId());
        TenantContext.runAs(owner.tenantId(), () -> {
            var report = profitLossReportService.getProfitLossReport(null, null, null, null, null, null);
            assertThat(report).isNotNull();
            return null;
        });
    }
}
