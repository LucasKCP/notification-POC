package com.notification.pipeline.job;

import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.dto.CreateJobRequest;
import com.notification.pipeline.dto.DeliveryTaskResponse;
import com.notification.pipeline.dto.JobDetailResponse;
import com.notification.pipeline.dto.JobSummaryResponse;
import com.notification.pipeline.dto.PagedResponse;
import jakarta.validation.Valid;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final NotificationJobService notificationJobService;
    private final JobQueryService jobQueryService;

    @PostMapping
    public Long createJob(@Valid @RequestBody CreateJobRequest request,
                          @AuthenticationPrincipal AuthenticatedAdmin admin) {
        return notificationJobService.createJob(request, admin);
    }

    @GetMapping
    public PagedResponse<JobSummaryResponse> listJobs(@RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return jobQueryService.listJobs(page, size);
    }

    @GetMapping("/{jobId}")
    public JobDetailResponse getJob(@PathVariable Long jobId) {
        return jobQueryService.getJob(jobId);
    }

    @GetMapping("/{jobId}/tasks")
    public PagedResponse<DeliveryTaskResponse> listTasks(@PathVariable Long jobId,
                                                         @RequestParam Optional<Channel> channel,
                                                         @RequestParam Optional<DeliveryStatus> status,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return jobQueryService.listTasks(jobId, channel, status, page, size);
    }
}
