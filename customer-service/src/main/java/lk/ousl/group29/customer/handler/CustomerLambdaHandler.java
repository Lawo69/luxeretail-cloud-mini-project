package lk.ousl.group29.customer.handler;

import com.amazonaws.serverless.exceptions.ContainerInitializationException;
import com.amazonaws.serverless.proxy.model.AwsProxyRequest;
import com.amazonaws.serverless.proxy.model.AwsProxyResponse;
import com.amazonaws.serverless.proxy.spring.SpringBootLambdaContainerHandler;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;

import lk.ousl.group29.customer.CustomerApplication;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class CustomerLambdaHandler implements RequestStreamHandler {

    private static final SpringBootLambdaContainerHandler<
            AwsProxyRequest, AwsProxyResponse> HANDLER;

    static {
        try {
            HANDLER = SpringBootLambdaContainerHandler
                    .getAwsProxyHandler(CustomerApplication.class);
        } catch (ContainerInitializationException e) {
            throw new RuntimeException(
                    "Could not initialize Customer Service", e);
        }
    }

    @Override
    public void handleRequest(
            InputStream inputStream,
            OutputStream outputStream,
            Context context) throws IOException {

        HANDLER.proxyStream(inputStream, outputStream, context);
    }
}