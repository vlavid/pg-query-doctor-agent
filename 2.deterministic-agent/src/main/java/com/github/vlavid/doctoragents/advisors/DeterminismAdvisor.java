package com.github.vlavid.doctoragents.advisors;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.ollama.api.OllamaOptions;

public class DeterminismAdvisor {
    public ChatOptions enforceDeterminism(String modelId) {
        return OllamaOptions.builder()
                .withModel(modelId)
                .withTemperature(0.0)
                .build();
    }
}
