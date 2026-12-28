package lk.ousl.group29.shipping;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@RestController
@RequestMapping("/shipments")
public class ShipmentController {
    private final ConcurrentMap<String, Shipment> shipments = new ConcurrentHashMap<>();

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Shipment create(@Valid @RequestBody CreateShipment request) {
        Shipment shipment = new Shipment(request.orderId(), UUID.randomUUID(), Status.PENDING);
        if (shipments.putIfAbsent(request.orderId(), shipment) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order already has a shipment");
        }
        return shipment;
    }

    @GetMapping("/{orderId}")
    public Shipment find(@PathVariable String orderId) {
        Shipment shipment = shipments.get(orderId);
        if (shipment == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found");
        }
        return shipment;
    }

    @PatchMapping("/{orderId}/status")
    public Shipment update(@PathVariable String orderId, @Valid @RequestBody UpdateStatus request) {
        Shipment shipment = shipments.computeIfPresent(orderId, (id, existing) ->
                new Shipment(id, existing.trackingId(), request.status()));
        if (shipment == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found");
        }
        return shipment;
    }

    public record CreateShipment(@NotBlank String orderId) {}

    public record UpdateStatus(@NotNull Status status) {}

    public record Shipment(String orderId, UUID trackingId, Status status) {}

    public enum Status {
        PENDING, SHIPPED, DELIVERED, CANCELLED
    }
}
