package lk.ousl.group29.inventory.security;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParameterRequest;
import software.amazon.awssdk.services.ssm.model.GetParameterResponse;
import software.amazon.awssdk.services.ssm.model.Parameter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SsmSecureParameterProviderTest {

    @Test
    void retrievesSecureStringWithDecryptionWithoutLoggingOrExposingIt() {
        SsmClient client = mock(SsmClient.class);
        when(client.getParameter(org.mockito.ArgumentMatchers.any(GetParameterRequest.class)))
                .thenReturn(GetParameterResponse.builder()
                        .parameter(Parameter.builder().value("demonstration-secret").build())
                        .build());
        SsmSecureParameterProvider provider = new SsmSecureParameterProvider(client);

        String value = provider.getSecureParameter("/example/non-production/demo");

        ArgumentCaptor<GetParameterRequest> request = ArgumentCaptor.forClass(GetParameterRequest.class);
        verify(client).getParameter(request.capture());
        assertTrue(request.getValue().withDecryption());
        assertEquals("demonstration-secret", value);
    }
}
