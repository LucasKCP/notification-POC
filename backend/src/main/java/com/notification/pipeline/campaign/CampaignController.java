package com.notification.pipeline.campaign;

import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.dto.JobDetailResponse;
import com.notification.pipeline.dto.JobSummaryResponse;
import com.notification.pipeline.dto.PagedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/campaigns")
@RequiredArgsConstructor
public class CampaignController {

    private final CampaignService campaignService;
    private final CampaignQueryService campaignQueryService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CampaignCreatedResponse createCampaign(@Valid @RequestPart("campaign") CreateCampaignRequest request,
                                                  @RequestPart("file") MultipartFile file,
                                                  @AuthenticationPrincipal AuthenticatedAdmin admin) {
        return campaignService.createCampaign(request, file, admin);
    }

    @GetMapping
    public PagedResponse<JobSummaryResponse> listCampaigns(@RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "10") int size) {
        return campaignQueryService.listCampaigns(page, size);
    }

    @GetMapping("/{campaignId}")
    public JobDetailResponse getCampaign(@PathVariable Long campaignId) {
        return campaignQueryService.getCampaign(campaignId);
    }

    @PostMapping("/{campaignId}/retry-failures")
    public RetryFailuresResponse retryFailures(@PathVariable Long campaignId) {
        return campaignService.retryFailures(campaignId);
    }
}
