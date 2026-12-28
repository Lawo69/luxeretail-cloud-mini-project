package lk.ousl.group29.customer.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/api/customers/health")
    public Map<String, String> health() {

        return Map.of(
                "service", "luxeretail-customer-service",
                "status", "UP"
        );
    }
}