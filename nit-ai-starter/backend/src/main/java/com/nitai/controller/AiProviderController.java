package com.nitai.controller;

import com.nitai.service.AiProviderService;
import com.nitai.service.AiProviderService.ProviderStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ai")
public class AiProviderController {

    private final AiProviderService aiProviderService;

    public AiProviderController(AiProviderService aiProviderService) {
        this.aiProviderService = aiProviderService;
    }

    @GetMapping("/providers")
    public List<ProviderStatus> getProviders() {
        return aiProviderService.getProviders();
    }
}
