package lk.ousl.group29.order.messaging;

import lk.ousl.group29.order.dto.OrderMessage;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@Profile("local")
public class InMemoryOrderMessagePublisher implements OrderMessagePublisher {

    private final List<OrderMessage> messages = new CopyOnWriteArrayList<>();

    @Override
    public void publish(OrderMessage message) {
        messages.add(message);
    }

    public List<OrderMessage> publishedMessages() {
        return List.copyOf(messages);
    }
}
