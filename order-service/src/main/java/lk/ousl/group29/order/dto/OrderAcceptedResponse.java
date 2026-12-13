package lk.ousl.group29.order.dto;

import lk.ousl.group29.order.model.OrderStatus;

public record OrderAcceptedResponse(String orderId, OrderStatus status) {
}
