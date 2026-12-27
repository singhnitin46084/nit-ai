package com.nitai.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;

@Service
@SuppressWarnings("deprecation")
public class AiProviderService {

    private static final String CHAT_SYSTEM_PROMPT =
            "You are NIT AI, a smart, concise, and helpful personal assistant. Give clear, direct, well-structured answers tailored to the user's request. Do not invent facts; state uncertainty when needed.";

    private static final Logger LOGGER = LoggerFactory.getLogger(AiProviderService.class);

    private final RestClient restClient;
    private final OperationalMetricsService metricsService;

    public AiProviderService(RestClient.Builder restClientBuilder) {
        this(restClientBuilder, null);
    }

    @Autowired
    public AiProviderService(
            RestClient.Builder restClientBuilder,
            ObjectProvider<OperationalMetricsService> metricsServiceProvider) {
        this.restClient = restClientBuilder.build();
        this.metricsService = metricsServiceProvider == null ? null : metricsServiceProvider.getIfAvailable();
    }

    @Value("${ai.providers.openai.api-key:}")
    private String openAiApiKey;
    @Value("${ai.providers.openai.model:gpt-4o-mini}")
    private String openAiModel;
    @Value("${ai.providers.anthropic.api-key:}")
    private String anthropicApiKey;
    @Value("${ai.providers.anthropic.model:claude-3-5-haiku-latest}")
    private String anthropicModel;
    @Value("${ai.providers.gemini.api-key:}")
    private String geminiApiKey;
    @Value("${ai.providers.gemini.model:gemini-2.0-flash}")
    private String geminiModel;
    @Value("${ai.providers.deepseek.api-key:}")
    private String deepSeekApiKey;
    @Value("${ai.providers.deepseek.model:deepseek-chat}")
    private String deepSeekModel;
    @Value("${ai.providers.perplexity.api-key:}")
    private String perplexityApiKey;
    @Value("${ai.providers.perplexity.model:sonar}")
    private String perplexityModel;
    @Value("${ai.providers.nvidia.api-key:}")
    private String nvidiaApiKey;
    @Value("${ai.providers.nvidia.model:meta/llama-3.3-70b-instruct}")
    private String nvidiaModel;
    @Value("${ai.providers.nvidia.image-model:black-forest-labs/flux.1-dev}")
    private String nvidiaImageModel;
    @Value("${ai.providers.nvidia.image-url:https://ai.api.nvidia.com/v1/genai/black-forest-labs/flux.1-dev}")
    private String nvidiaImageUrl;
    @Value("${ai.web-search.api-key:}")
    private String webSearchApiKey;
    @Value("${ai.providers.max-tokens:1024}")
    private int aiMaxTokens;

    public List<ProviderStatus> getProviders() {
        return List.of(
                new ProviderStatus("openai", "ChatGPT", configured(openAiApiKey), openAiModel),
                new ProviderStatus("anthropic", "Claude", configured(anthropicApiKey), anthropicModel),
                new ProviderStatus("gemini", "Gemini", configured(geminiApiKey), geminiModel),
                new ProviderStatus("deepseek", "DeepSeek", configured(deepSeekApiKey), deepSeekModel),
                new ProviderStatus("perplexity", "Perplexity", configured(perplexityApiKey), perplexityModel),
                new ProviderStatus("nvidia", "NIT AI", configured(nvidiaApiKey), nvidiaModel)
        );
    }

    public String generateDraft(String provider, String prompt) {
        return switch (provider.toLowerCase()) {
            case "openai" -> generateOpenAiDraft(prompt);
            case "anthropic" -> generateAnthropicDraft(prompt);
            case "gemini" -> generateGeminiDraft(prompt);
            case "deepseek" -> generateOpenAiCompatibleDraft(
                    "DeepSeek", "https://api.deepseek.com/chat/completions",
                    requiredKey(deepSeekApiKey, "DEEPSEEK_API_KEY"), deepSeekModel, prompt);
            case "perplexity" -> generateOpenAiCompatibleDraft(
                    "Perplexity", "https://api.perplexity.ai/chat/completions",
                    requiredKey(perplexityApiKey, "PERPLEXITY_API_KEY"), perplexityModel, prompt);
            case "nvidia" -> generateOpenAiCompatibleDraft(
                    "NVIDIA", "https://integrate.api.nvidia.com/v1/chat/completions",
                    requiredKey(nvidiaApiKey, "NVIDIA_API_KEY"), nvidiaModel, prompt);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown AI provider: " + provider);
        };
    }

    public String chat(String provider, List<ChatMessage> messages) {
        validateChatMessages(messages);
        if (provider == null || provider.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a supported AI provider.");
        }

        return switch (provider.toLowerCase(Locale.ROOT)) {
            case "openai" -> generateOpenAiCompatibleChat(
                    "ChatGPT", "https://api.openai.com/v1/chat/completions",
                    requiredKey(openAiApiKey, "OPENAI_API_KEY"), openAiModel, messages);
            case "deepseek" -> generateOpenAiCompatibleChat(
                    "DeepSeek", "https://api.deepseek.com/chat/completions",
                    requiredKey(deepSeekApiKey, "DEEPSEEK_API_KEY"), deepSeekModel, messages);
            case "perplexity" -> generateOpenAiCompatibleChat(
                    "Perplexity", "https://api.perplexity.ai/chat/completions",
                    requiredKey(perplexityApiKey, "PERPLEXITY_API_KEY"), perplexityModel, messages);
            case "nvidia" -> generateOpenAiCompatibleChat(
                    "NVIDIA", "https://integrate.api.nvidia.com/v1/chat/completions",
                    requiredKey(nvidiaApiKey, "NVIDIA_API_KEY"), nvidiaModel, messages);
            case "anthropic" -> generateAnthropicChat(messages);
            case "gemini" -> generateGeminiChat(messages);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown AI provider: " + provider);
        };
    }

    private String generateOpenAiDraft(String prompt) {
        return generateOpenAiCompatibleDraft(
                "ChatGPT", "https://api.openai.com/v1/chat/completions",
                requiredKey(openAiApiKey, "OPENAI_API_KEY"), openAiModel, prompt);
    }

    private String generateOpenAiCompatibleDraft(
            String provider, String endpoint, String apiKey, String model, String prompt) {
        JsonNode response = execute(provider, post(endpoint)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .body(chatRequest(model, prompt)));
        return requireText(response == null ? null
                : response.path("choices").path(0).path("message").path("content").asText(), provider);
    }

    private String generateAnthropicDraft(String prompt) {
        String apiKey = requiredKey(anthropicApiKey, "ANTHROPIC_API_KEY");
        JsonNode response = execute("Claude", post("https://api.anthropic.com/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .body(Map.of(
                        "model", anthropicModel,
                        "max_tokens", 400,
                        "messages", List.of(Map.of("role", "user", "content", prompt)))));
        return requireText(response == null ? null : response.path("content").path(0).path("text").asText(),
                "Claude");
    }

    private String generateGeminiDraft(String prompt) {
        String apiKey = requiredKey(geminiApiKey, "GEMINI_API_KEY");
        JsonNode response = execute("Gemini", post(
                "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent")
                .header("x-goog-api-key", apiKey)
                .body(Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))))));
        return requireText(response == null ? null
                : response.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(),
                "Gemini");
    }

    public GeneratedImage generateImage(String provider, String prompt, String aspectRatio) {
        if (prompt == null || prompt.isBlank() || prompt.length() > 2_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image prompt must be between 1 and 2000 characters.");
        }
        String normalizedProvider = provider == null ? "" : provider.toLowerCase(Locale.ROOT);
        if (!"nvidia".equals(normalizedProvider)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Image generation currently supports the NVIDIA provider.");
        }
        String apiKey = requiredKey(nvidiaApiKey, "NVIDIA_API_KEY");
        String resolvedAspect = (aspectRatio == null || aspectRatio.isBlank()) ? "1:1" : aspectRatio;
        int[] dimensions = resolveAspectDimensions(resolvedAspect);
        Map<String, Object> body = nvidiaImageUrl.contains("stable-diffusion")
                ? Map.of(
                        "prompt", prompt.trim(),
                        "aspect_ratio", resolvedAspect,
                        "mode", "text-to-image",
                        "steps", 30,
                        "cfg_scale", 5)
                : Map.of(
                        "prompt", prompt.trim(),
                        "width", dimensions[0],
                        "height", dimensions[1],
                        "steps", 4);
        JsonNode response = execute("NVIDIA Image (" + nvidiaImageModel + ")", post(nvidiaImageUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .body(body));
        String base64 = extractImageBase64(response);
        if (base64 == null || base64.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "NVIDIA Image returned an empty image payload");
        }
        return new GeneratedImage("nvidia", nvidiaImageModel, "image/png", base64.trim(), prompt.trim());
    }

    private int[] resolveAspectDimensions(String aspectRatio) {
        if (aspectRatio == null) {
            return new int[]{1024, 1024};
        }
        return switch (aspectRatio) {
            case "16:9" -> new int[]{1344, 768};
            case "9:16" -> new int[]{768, 1344};
            case "4:5" -> new int[]{896, 1152};
            default -> new int[]{1024, 1024};
        };
    }

    private String extractImageBase64(JsonNode response) {
        if (response == null) {
            return null;
        }
        String artifact = response.path("artifacts").path(0).path("base64").asText("");
        if (!artifact.isBlank()) {
            return artifact;
        }
        String direct = response.path("image").asText("");
        if (!direct.isBlank()) {
            return direct;
        }
        return response.path("data").path(0).path("b64_json").asText("");
    }

    private String buildChatSystemPrompt(List<ChatMessage> messages) {
        boolean webSearchEnabled = messages.stream().anyMatch(m -> Boolean.TRUE.equals(m.webSearch()));
        if (!webSearchEnabled) {
            return CHAT_SYSTEM_PROMPT;
        }
        StringBuilder prompt = new StringBuilder(CHAT_SYSTEM_PROMPT)
                .append(" You have web search capability. When the user asks about current events, recent information, or anything you are not certain about, say you can search the web and summarize findings concisely.");
        if (configured(webSearchApiKey)) {
            String query = messages.stream()
                    .filter(m -> "user".equals(m.role()))
                    .reduce((first, second) -> second)
                    .map(ChatMessage::content)
                    .orElse("");
            String searchContext = fetchTavilySearchContext(query);
            if (!searchContext.isBlank()) {
                prompt.append("\n\nLive web search results:\n").append(searchContext);
            }
        }
        return prompt.toString();
    }

    private String fetchTavilySearchContext(String query) {
        if (query == null || query.isBlank()) {
            return "";
        }
        try {
            JsonNode response = restClient.post()
                    .uri("https://api.tavily.com/search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "api_key", webSearchApiKey,
                            "query", query.length() > 400 ? query.substring(0, 400) : query,
                            "max_results", 3,
                            "search_depth", "basic"))
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null || !response.path("results").isArray()) {
                return "";
            }
            StringBuilder context = new StringBuilder();
            for (JsonNode item : response.path("results")) {
                String title = item.path("title").asText("");
                String url = item.path("url").asText("");
                String snippet = item.path("content").asText("");
                if (!title.isBlank() || !snippet.isBlank()) {
                    context.append("- ").append(title).append(" (").append(url).append("): ")
                            .append(snippet.length() > 300 ? snippet.substring(0, 300) : snippet)
                            .append('\n');
                }
            }
            return context.toString();
        } catch (RestClientResponseException | ResourceAccessException exception) {
            LOGGER.warn("web_search_failed error={}", exception.getMessage());
            return "";
        }
    }

    private String generateOpenAiCompatibleChat(
            String provider, String endpoint, String apiKey, String model, List<ChatMessage> messages) {
        List<Map<String, Object>> requestMessages = new ArrayList<>();
        requestMessages.add(Map.of("role", "system", "content", buildChatSystemPrompt(messages)));
        messages.forEach(message -> {
            List<Map<String, Object>> contentParts = new ArrayList<>();
            contentParts.add(Map.of("type", "text", "text", message.content()));
            if (message.attachments() != null) {
                for (Attachment attachment : message.attachments()) {
                    contentParts.add(Map.of(
                            "type", "image_url",
                            "image_url", Map.of("url", "data:" + attachment.mimeType() + ";base64," + attachment.data())));
                }
            }
            requestMessages.add(Map.of("role", message.role(), "content", contentParts));
        });
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("model", model);
        body.put("messages", requestMessages);
        body.put("max_tokens", Math.max(64, aiMaxTokens));
        body.put("stream", false);
        if (isNemotronModel(model)) {
            body.put("chat_template_kwargs", Map.of("enable_thinking", false));
        }
        JsonNode response = execute(provider, post(endpoint)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .body(body));
        return requireText(response == null ? null
                : response.path("choices").path(0).path("message").path("content").asText(), provider);
    }

    private String generateAnthropicChat(List<ChatMessage> messages) {
        String apiKey = requiredKey(anthropicApiKey, "ANTHROPIC_API_KEY");
        List<Map<String, String>> requestMessages = messages.stream()
                .map(message -> Map.of("role", message.role(), "content", message.content()))
                .toList();
        JsonNode response = execute("Claude", post("https://api.anthropic.com/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .body(Map.of(
                        "model", anthropicModel,
                        "max_tokens", Math.max(64, aiMaxTokens),
                        "system", buildChatSystemPrompt(messages),
                        "messages", requestMessages)));
        return requireText(response == null ? null : response.path("content").path(0).path("text").asText(),
                "Claude");
    }

    private String generateGeminiChat(List<ChatMessage> messages) {
        String apiKey = requiredKey(geminiApiKey, "GEMINI_API_KEY");
        List<Map<String, Object>> contents = messages.stream()
                .map(message -> Map.<String, Object>of(
                        "role", "assistant".equals(message.role()) ? "model" : "user",
                        "parts", List.of(Map.of("text", message.content()))))
                .toList();
        JsonNode response = execute("Gemini", post(
                "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent")
                .header("x-goog-api-key", apiKey)
                .body(Map.of(
                        "systemInstruction", Map.of("parts", List.of(Map.of("text", CHAT_SYSTEM_PROMPT))),
                        "contents", contents)));
        return requireText(response == null ? null
                : response.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(),
                "Gemini");
    }

    private void validateChatMessages(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty() || messages.size() > 19 || messages.size() % 2 == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Chat history must end with a user message and contain at most 19 entries.");
        }
        for (int index = 0; index < messages.size(); index++) {
            ChatMessage message = messages.get(index);
            String expectedRole = index % 2 == 0 ? "user" : "assistant";
            if (message == null
                    || !expectedRole.equals(message.role())
                    || message.content() == null
                    || message.content().isBlank()
                    || message.content().length() > 10_000) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Chat history must alternate non-empty user and assistant messages.");
            }
        }
    }

    private RestClient.RequestBodySpec post(String url) {
        return restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode execute(String provider, RestClient.RequestBodySpec request) {
        long startedAt = System.nanoTime();
        boolean success = false;
        try {
            JsonNode result = request.retrieve().body(JsonNode.class);
            success = true;
            return result;
        } catch (RestClientResponseException exception) {
            String body = exception.getResponseBodyAsString();
            LOGGER.warn("provider_upstream_failure provider={} status={} body={}", provider,
                    exception.getStatusCode().value(), body);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    provider + " request failed (upstream HTTP " + exception.getStatusCode().value() + ")");
        } catch (ResourceAccessException exception) {
            LOGGER.warn("provider_unreachable provider={} error={}", provider, exception.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    provider + " API is unreachable");
        } finally {
            if (metricsService != null) {
                long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
                metricsService.recordProviderCall(provider, success, durationMs);
            }
        }
    }

    private Map<String, Object> chatRequest(String model, String prompt) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", "Write a clear, polite, ready-to-send reply. Do not invent facts."),
                Map.of("role", "user", "content", prompt)));
        body.put("max_tokens", Math.max(400, aiMaxTokens));
        if (isNemotronModel(model)) {
            body.put("chat_template_kwargs", Map.of("enable_thinking", false));
        }
        return body;
    }

    private boolean isNemotronModel(String model) {
        return model != null && model.toLowerCase(Locale.ROOT).contains("nemotron");
    }

    private String requiredKey(String apiKey, String environmentVariable) {
        if (!configured(apiKey)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Configure " + environmentVariable + " to use this provider");
        }
        return apiKey;
    }

    private boolean configured(String apiKey) {
        return apiKey != null && !apiKey.isBlank();
    }

    private String requireText(String text, String provider) {
        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    provider + " returned an empty response");
        }
        return text.trim();
    }

    public record ProviderStatus(String id, String name, boolean configured, String model) {
    }

    public record ChatMessage(String role, String content, List<Attachment> attachments, Boolean webSearch) {
        public ChatMessage(String role, String content) {
            this(role, content, List.of(), false);
        }
    }

    public record Attachment(String mimeType, String data) {
    }

    public record GeneratedImage(String provider, String model, String mimeType, String imageBase64, String prompt) {
    }
}
