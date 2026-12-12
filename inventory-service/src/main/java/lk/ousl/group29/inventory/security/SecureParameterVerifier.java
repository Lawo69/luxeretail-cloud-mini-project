package lk.ousl.group29.inventory.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("aws")
public class SecureParameterVerifier implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecureParameterVerifier.class);

    private final SecureParameterProvider parameterProvider;
    private final String parameterName;

    public SecureParameterVerifier(
            SecureParameterProvider parameterProvider,
            @Value("${security.demo-parameter-name:}") String parameterName) {
        this.parameterProvider = parameterProvider;
        this.parameterName = parameterName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (parameterName.isBlank()) {
            LOGGER.info("Secure demonstration parameter verification is disabled");
            return;
        }
        String parameterValue = parameterProvider.getSecureParameter(parameterName);
        if (parameterValue == null || parameterValue.isBlank()) {
            throw new IllegalStateException("Configured secure demonstration parameter is empty");
        }
        LOGGER.info("Secure demonstration parameter loaded successfully");
    }
}
