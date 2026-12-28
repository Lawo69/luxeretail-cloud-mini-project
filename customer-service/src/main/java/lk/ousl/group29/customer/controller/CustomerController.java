package lk.ousl.group29.customer.controller;

import jakarta.validation.Valid;

import lk.ousl.group29.customer.dto.CreateCustomerRequest;
import lk.ousl.group29.customer.dto.UpdateCustomerRequest;
import lk.ousl.group29.customer.dto.UpdateCustomerStatusRequest;
import lk.ousl.group29.customer.model.Customer;
import lk.ousl.group29.customer.repository.CustomerRepository;
import lk.ousl.group29.customer.service.CustomerService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public ResponseEntity<Customer> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request) {

        Customer customer = customerService.createCustomer(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(customer);
    }

    @GetMapping
    public ResponseEntity<CustomerRepository.CustomerPage> getCustomers(
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String cursor) {

        return ResponseEntity.ok(
                customerService.getCustomers(limit, cursor)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<Customer> getCustomer(
            @PathVariable String id) {

        return ResponseEntity.ok(
                customerService.getCustomer(id)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<Customer> updateCustomer(
            @PathVariable String id,
            @Valid @RequestBody UpdateCustomerRequest request) {

        return ResponseEntity.ok(
                customerService.updateCustomer(id, request)
        );
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Customer> updateCustomerStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateCustomerStatusRequest request) {

        return ResponseEntity.ok(
                customerService.updateCustomerStatus(id, request)
        );
    }
}
