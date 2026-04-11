package com.notification.pipeline.provider;

import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.delivery.Channel;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/provider")
@RequiredArgsConstructor
public class ProviderController {

    private final SimulatedProviderService simulatedProviderService;
    private final TenantContext tenantContext;

    @PostMapping("/email/send")
    public ResponseEntity<ProviderSendResponse> sendEmail(@Valid @RequestBody ProviderSendRequest request) {
        return send(Channel.EMAIL, request);
    }

    @PostMapping("/sms/send")
    public ResponseEntity<ProviderSendResponse> sendSms(@Valid @RequestBody ProviderSendRequest request) {
        return send(Channel.SMS, request);
    }

    @PostMapping("/push/send")
    public ResponseEntity<ProviderSendResponse> sendPush(@Valid @RequestBody ProviderSendRequest request) {
        return send(Channel.PUSH, request);
    }

    private ResponseEntity<ProviderSendResponse> send(Channel channel, ProviderSendRequest request) {
        ProviderDispatchResult result = simulatedProviderService.send(
                channel,
                tenantContext.requireTenantId(),
                null,
                request.provider(),
                request.destination(),
                request.payload()
        );
        ProviderSendResponse response = new ProviderSendResponse(
                channel,
                result.provider(),
                result.sendResult().success(),
                result.sendResult().retryable(),
                result.rateLimited(),
                result.sendResult().providerMessageId(),
                result.sendResult().errorCode(),
                result.sendResult().errorMessage(),
                result.simulatedLatencyMs(),
                result.loggedAt(),
                result.sendResult().responsePayload()
        );

        if (result.rateLimited()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }
        if (!result.sendResult().success() && !result.sendResult().retryable()) {
            return ResponseEntity.unprocessableEntity().body(response);
        }
        if (!result.sendResult().success()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        }
        return ResponseEntity.ok(response);
    }
}
