package lk.ousl.group29.order.messaging;

import lk.ousl.group29.order.dto.OrderMessage;

public interface OrderMessagePublisher {
    void publish(OrderMessage message);
}
