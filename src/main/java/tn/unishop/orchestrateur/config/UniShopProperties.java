package tn.unishop.orchestrateur.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.math.BigDecimal;
import java.time.Duration;

@ConfigurationProperties(prefix = "unishop")
public record UniShopProperties(Api api, BigDecimal seuilValidation) {
    public record Api(String baseUrl, Duration timeout) { }
}
