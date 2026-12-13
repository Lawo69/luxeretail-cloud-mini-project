package lk.ousl.group29.order.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import lk.ousl.group29.order.OrderApplication;
import lk.ousl.group29.order.service.DispatchRecoveryResult;
import lk.ousl.group29.order.service.OrderDispatchService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Map;

public class OrderRecoveryHandler implements RequestHandler<Map<String, Object>, DispatchRecoveryResult> {

    private final OrderDispatchService dispatchService;

    public OrderRecoveryHandler() {
        this(ApplicationContextHolder.CONTEXT.getBean(OrderDispatchService.class));
    }

    public OrderRecoveryHandler(OrderDispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @Override
    public DispatchRecoveryResult handleRequest(Map<String, Object> event, Context context) {
        return dispatchService.recoverPendingDispatches();
    }

    private static ConfigurableApplicationContext createApplicationContext() {
        SpringApplication application = new SpringApplication(OrderApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        return application.run();
    }

    private static final class ApplicationContextHolder {
        private static final ConfigurableApplicationContext CONTEXT = createApplicationContext();

        private ApplicationContextHolder() {
        }
    }
}
