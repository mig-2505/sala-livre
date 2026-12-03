package br.com.portfolio.reservas.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("assistente.openai")
public record OpenAiProperties(boolean enabled, String apiKey, String model) {
    @Override
    public String toString() {
        return "OpenAiProperties[enabled=" + enabled + ", model=" + model + "]";
    }
}
