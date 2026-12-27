package com.nitai.controller;

import java.util.List;

import com.nitai.service.AiProviderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/ai")
public class AiChatController {

    private final AiProviderService aiProviderService;

    public AiChatController(AiProviderService aiProviderService) {
        this.aiProviderService = aiProviderService;
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        validateConversation(request.messages());
        String reply = aiProviderService.chat(
                request.provider(),
                request.messages().stream()
                        .map(message -> new AiProviderService.ChatMessage(
                                message.role(),
                                message.content(),
                                message.attachments() == null ? List.of()
                                        : message.attachments().stream()
                                                .map(a -> new AiProviderService.Attachment(a.mimeType(), a.data()))
                                                .toList(),
                                message.webSearch()))
                        .toList());
        return new ChatResponse(request.provider(), reply);
    }

    @PostMapping("/image")
    public ImageResponse generateImage(@Valid @RequestBody ImageRequest request) {
        AiProviderService.GeneratedImage image = aiProviderService.generateImage(
                request.provider(), request.prompt(), request.aspectRatio());
        return new ImageResponse(
                image.provider(),
                image.model(),
                image.mimeType(),
                image.imageBase64(),
                image.prompt());
    }

    private void validateConversation(List<ChatTurn> messages) {
        if (messages.size() % 2 == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Chat history must end with a user message.");
        }
        for (int index = 0; index < messages.size(); index++) {
            String expectedRole = index % 2 == 0 ? "user" : "assistant";
            if (messages.get(index) == null || !expectedRole.equals(messages.get(index).role())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Chat history must alternate user and assistant messages.");
            }
        }
    }

    public record ChatRequest(
            @NotBlank @Pattern(regexp = "openai|anthropic|gemini|deepseek|perplexity|nvidia") String provider,
            @NotEmpty @Size(max = 19) List<@NotNull @Valid ChatTurn> messages) {
    }

    public record ChatTurn(
            @NotBlank @Pattern(regexp = "user|assistant") String role,
            @NotBlank @Size(max = 10_000) String content,
            List<@Valid Attachment> attachments,
            Boolean webSearch) {
        public ChatTurn(String role, String content) {
            this(role, content, List.of(), false);
        }
    }

    public record Attachment(
            @NotBlank @Size(max = 128) String mimeType,
            @NotBlank String data) {
    }

    public record ChatResponse(String provider, String reply) {
    }

    public record ImageRequest(
            @NotBlank @Pattern(regexp = "openai|anthropic|gemini|deepseek|perplexity|nvidia") String provider,
            @NotBlank @Size(max = 2_000) String prompt,
            @Pattern(regexp = "1:1|16:9|9:16|4:5") String aspectRatio) {
    }

    public record ImageResponse(String provider, String model, String mimeType, String imageBase64, String prompt) {
    }
}
