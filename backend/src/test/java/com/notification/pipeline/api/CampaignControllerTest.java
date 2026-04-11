package com.notification.pipeline.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.auth.JwtAuthenticationFilter;
import com.notification.pipeline.auth.JwtService;
import com.notification.pipeline.auth.TenantScopeFilter;
import com.notification.pipeline.campaign.CampaignController;
import com.notification.pipeline.campaign.CampaignCreatedResponse;
import com.notification.pipeline.campaign.CampaignQueryService;
import com.notification.pipeline.campaign.CampaignService;
import com.notification.pipeline.campaign.RetryFailuresResponse;
import com.notification.pipeline.common.ApiExceptionHandler;
import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.config.ApplicationConfig;
import com.notification.pipeline.config.SecurityConfig;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.dto.JobDetailResponse;
import com.notification.pipeline.dto.PagedResponse;
import com.notification.pipeline.job.AudienceType;
import com.notification.pipeline.job.JobStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CampaignController.class)
@Import({ApplicationConfig.class, SecurityConfig.class, JwtAuthenticationFilter.class, TenantScopeFilter.class, ApiExceptionHandler.class, TenantContext.class})
class CampaignControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CampaignService campaignService;

    @MockBean
    private CampaignQueryService campaignQueryService;

    @MockBean
    private JwtService jwtService;

    @Test
    void createsCampaignViaMultipartCsvEndpoint() throws Exception {
        when(campaignService.createCampaign(any(), any(), any()))
                .thenReturn(new CampaignCreatedResponse(42L, 3, true));

        MockMultipartFile campaign = new MockMultipartFile(
                "campaign",
                "",
                MediaType.APPLICATION_JSON_VALUE,
                objectMapper.createObjectNode()
                        .put("campaignName", "CSV Campaign")
                        .put("title", "Payment Reminder")
                        .put("body", "Please review your account activity.")
                        .put("scheduledAt", "2026-04-11T10:00:00Z")
                        .set("channels", objectMapper.valueToTree(List.of("EMAIL", "SMS", "PUSH")))
                        .toString()
                        .getBytes()
        );
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "recipients.csv",
                "text/csv",
                "userId,email\ncsv-001,alice@example.com\n".getBytes()
        );

        mockMvc.perform(multipart("/campaigns")
                        .file(campaign)
                        .file(file)
                        .with(adminAuth())
                        .header(TenantScopeFilter.TENANT_HEADER, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.recipientCount").value(3))
                .andExpect(jsonPath("$.enqueued").value(true));
    }

    @Test
    void listsCampaignsFromRequestedRoute() throws Exception {
        when(campaignQueryService.listCampaigns(eq(0), eq(10)))
                .thenReturn(new PagedResponse<>(
                        List.of(new com.notification.pipeline.dto.JobSummaryResponse(
                                42L,
                                "CSV Campaign",
                                "Payment Reminder",
                                JobStatus.DELIVERING,
                                OffsetDateTime.parse("2026-04-09T10:00:00Z"),
                                OffsetDateTime.parse("2026-04-09T09:00:00Z"),
                                Set.of(Channel.EMAIL, Channel.SMS),
                                3,
                                1,
                                0,
                                0
                        )),
                        0,
                        10,
                        1,
                        1
                ));

        mockMvc.perform(get("/campaigns")
                        .with(adminAuth())
                        .header(TenantScopeFilter.TENANT_HEADER, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(42))
                .andExpect(jsonPath("$.content[0].campaignName").value("CSV Campaign"));
    }

    @Test
    void returnsCampaignDetail() throws Exception {
        when(campaignQueryService.getCampaign(42L))
                .thenReturn(new JobDetailResponse(
                        42L,
                        "CSV Campaign",
                        "Payment Reminder",
                        "Please review your account activity.",
                        AudienceType.CSV_UPLOAD,
                        JobStatus.COMPLETED,
                        OffsetDateTime.parse("2026-04-09T10:00:00Z"),
                        OffsetDateTime.parse("2026-04-09T09:00:00Z"),
                        OffsetDateTime.parse("2026-04-09T10:01:00Z"),
                        "admin",
                        Set.of(Channel.EMAIL),
                        1,
                        0,
                        0,
                        1,
                        0,
                        0,
                        List.of()
                ));

        mockMvc.perform(get("/campaigns/42")
                        .with(adminAuth())
                        .header(TenantScopeFilter.TENANT_HEADER, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.audienceType").value("CSV_UPLOAD"));
    }

    @Test
    void retriesFailedCampaignDeliveries() throws Exception {
        when(campaignService.retryFailures(42L))
                .thenReturn(new RetryFailuresResponse(42L, 2));

        mockMvc.perform(post("/campaigns/42/retry-failures")
                        .with(adminAuth())
                        .header(TenantScopeFilter.TENANT_HEADER, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaignId").value(42))
                .andExpect(jsonPath("$.requeuedCount").value(2));
    }

    private RequestPostProcessor adminAuth() {
        return SecurityMockMvcRequestPostProcessors.authentication(
                new UsernamePasswordAuthenticationToken(
                        new AuthenticatedAdmin(1L, "admin", Set.of(1L, 2L)),
                        "token",
                        List.of()
                )
        );
    }
}
