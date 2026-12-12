package lk.ousl.group29.inventory.security;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParameterRequest;

@Component
@Profile("aws")
public class SsmSecureParameterProvider implements SecureParameterProvider {

    private final SsmClient ssmClient;

    public SsmSecureParameterProvider(SsmClient ssmClient) {
        this.ssmClient = ssmClient;
    }

    @Override
    public String getSecureParameter(String parameterName) {
        GetParameterRequest request = GetParameterRequest.builder()
                .name(parameterName)
                .withDecryption(true)
                .build();
        return ssmClient.getParameter(request).parameter().value();
    }
}
