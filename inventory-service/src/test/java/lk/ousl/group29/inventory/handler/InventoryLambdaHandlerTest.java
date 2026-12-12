package lk.ousl.group29.inventory.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class InventoryLambdaHandlerTest {

    @Test
    void invokesApiGatewayRestHealthRouteThroughLambdaAdapter() throws Exception {
        String response = invokeHealthHandler();
        JsonNode proxyResponse = new ObjectMapper().readTree(response);

        assertEquals(200, proxyResponse.get("statusCode").asInt());
        assertTrue(proxyResponse.get("body").asText().contains("luxeretail-inventory-service"));
    }

    static String invokeHealthHandler() throws Exception {
        String event = apiGatewayEvent("/api/inventory/health");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new InventoryLambdaHandler().handleRequest(
                new ByteArrayInputStream(event.getBytes(StandardCharsets.UTF_8)),
                output,
                mock(Context.class));
        return output.toString(StandardCharsets.UTF_8);
    }

    private static String apiGatewayEvent(String path) {
        return """
                {
                  "resource":"%s",
                  "path":"%s",
                  "httpMethod":"GET",
                  "headers":{"Host":"localhost"},
                  "multiValueHeaders":{},
                  "requestContext":{
                    "accountId":"test",
                    "resourceId":"test",
                    "stage":"test",
                    "requestId":"test-request",
                    "identity":{},
                    "resourcePath":"%s",
                    "httpMethod":"GET",
                    "apiId":"test"
                  },
                  "isBase64Encoded":false
                }
                """.formatted(path, path, path);
    }
}
