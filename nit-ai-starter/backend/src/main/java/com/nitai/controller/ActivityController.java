package com.nitai.controller;

import java.util.List;

import com.nitai.api.ActivityEventResponse;
import com.nitai.service.ActivityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/activity")
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping
    public List<ActivityEventResponse> getRecentActivity() {
        return activityService.getRecentActivity();
    }
}
