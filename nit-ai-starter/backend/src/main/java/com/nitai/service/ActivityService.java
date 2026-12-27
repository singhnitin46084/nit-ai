package com.nitai.service;

import java.time.LocalDateTime;
import java.util.List;

import com.nitai.api.ActivityEventResponse;
import com.nitai.entity.ActivityEvent;
import com.nitai.entity.ActivityEventType;
import com.nitai.entity.ActivityOutcome;
import com.nitai.repository.ActivityEventRepository;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class ActivityService {

    private final ActivityEventRepository activityEventRepository;

    public ActivityService(ActivityEventRepository activityEventRepository) {
        this.activityEventRepository = activityEventRepository;
    }

    public void record(Long messageId, ActivityEventType eventType, ActivityOutcome outcome) {
        activityEventRepository.save(new ActivityEvent(
                messageId,
                eventType,
                outcome,
                MDC.get("correlationId"),
                LocalDateTime.now()));
    }

    public List<ActivityEventResponse> getRecentActivity() {
        return activityEventRepository.findTop100ByOrderByCreatedAtDescIdDesc().stream()
                .map(ActivityEventResponse::from)
                .toList();
    }
}
