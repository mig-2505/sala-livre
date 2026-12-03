package br.com.portfolio.reservas.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.StringUtils;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(GoogleCalendarConfig.Credenciais.class)
public class GoogleCalendarConfig {
    @ConfigurationProperties("calendar")
    public record Credenciais(boolean enabled, String id, String clientId, String clientSecret, String refreshToken) {
        public Credenciais {
            if (enabled && !(StringUtils.hasText(id) && StringUtils.hasText(clientId)
                    && StringUtils.hasText(clientSecret) && StringUtils.hasText(refreshToken))) {
                throw new IllegalStateException("Preencha as quatro configurações do Google Calendar.");
            }
        }

        @Override
        public String toString() {
            return "Google Calendar (enabled=" + enabled + ")";
        }
    }
}
