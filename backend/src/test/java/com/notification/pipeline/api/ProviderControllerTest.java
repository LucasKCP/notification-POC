package com.notification.pipeline.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.auth.JwtAuthenticationFilter;
import com.notification.pipeline.auth.JwtService;
import com.notification.pipeline.auth.TenantScopeFilter;
import com.notification.pipeline.common.ApiExceptionHandler;
import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.config.ApplicationConfig;
import com.notification.pipeline.config.SecurityConfig;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.provider.ProviderController;
import com.notification.pipeline.provider.ProviderDispatchResult;
import com.notification.pipeline.provider.ProviderSendRequest;
import com.notification.pipeline.provider.SimulatedProviderService;
import com.notification.pipeline.sender.SendResult;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProviderController.class)
@Import({ApplicationConfig.class, SecurityConfig.class, JwtAuthenticationFilter.class, TenantScopeFilter.class, ApiExceptionHandler.class, TenantContext.class})
class ProviderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SimulatedProviderService simulatedProviderService;

    @MockBean
    private JwtService jwtService;

    @Test
    void sendsEmailThroughProviderEndpoint() throws Exception {
        when(simulatedProviderService.send(eq(Channel.EMAIL), eq(1L), eq(null), any(), any(), any()))
                .thenReturn(new ProviderDispatchResult(
                        "SIMULATED_EMAIL",
                        new SendResult(
                                true,
                                false,
                                "SIMULATED_EMAIL-123",
                                null,
                                null,
                                objectMapper.createObjectNode().put("mode", "sent")
                        ),
                        false,
                        75,
                        OffsetDateTime.parse("2026-04-09T00:00:00Z")
                ));

        mockMvc.perform(post("/provider/email/send")
                        .with(adminAuth())
                        .header(TenantScopeFilter.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new ProviderSendRequest(
                                "alice@example.com",
                                null,
                                objectMapper.createObjectNode().put("body", "hello")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("EMAIL"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.providerMessageId").value("SIMULATED_EMAIL-123"));
    }

    @Test
    void returnsTooManyRequestsWhenRateLimited() throws Exception {
        when(simulatedProviderService.send(eq(Channel.SMS), eq(1L), eq(null), any(), any(), any()))
                .thenReturn(new ProviderDispatchResult(
                        "SIMULATED_SMS",
                        new SendResult(
                                false,
                                true,
                                null,
                                "RATE_LIMITED",
                                "SIMULATED_SMS rate limit reached for channel sms",
                                objectMapper.createObjectNode().put("mode", "rate_limited")
                        ),
                        true,
                        90,
                        OffsetDateTime.parse("2026-04-09T00:00:00Z")
                ));

        mockMvc.perform(post("/provider/sms/send")
                        .with(adminAuth())
                        .header(TenantScopeFilter.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new ProviderSendRequest(
                                "+60120000000",
                                null,
                                objectMapper.createObjectNode().put("body", "hello")
                        ))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.channel").value("SMS"))
                .andExpect(jsonPath("$.rateLimited").value(true))
                .andExpect(jsonPath("$.errorCode").value("RATE_LIMITED"));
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
