package lk.ousl.group29.customer.service;

import lk.ousl.group29.customer.dto.CreateCustomerRequest;
import lk.ousl.group29.customer.dto.UpdateCustomerRequest;
import lk.ousl.group29.customer.dto.UpdateCustomerStatusRequest;
import lk.ousl.group29.customer.exception.CustomerNotFoundException;
import lk.ousl.group29.customer.model.Customer;
import lk.ousl.group29.customer.model.CustomerStatus;
import lk.ousl.group29.customer.repository.CustomerRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public Customer createCustomer(CreateCustomerRequest request) {

        Instant now = Instant.now();

        Customer customer = new Customer(
                UUID.randomUUID().toString(),
                request.fullName().trim(),
                normalizeEmail(request.email()),
                normalizeOptional(request.phone()),
                normalizeOptional(request.shippingAddress()),
                CustomerStatus.ACTIVE,
                now,
                now
        );

        return customerRepository.create(customer);
    }

    public Customer getCustomer(String customerId) {

        return customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new CustomerNotFoundException(customerId));
    }

    public CustomerRepository.CustomerPage getCustomers(
            int limit, String cursor) {

        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limit must be between 1 and 100"
            );
        }

        if (cursor != null && cursor.length() > 128) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination cursor"
            );
        }

        return customerRepository.findPage(
                limit,
                normalizeOptional(cursor)
        );
    }

    public Customer updateCustomer(
            String customerId,
            UpdateCustomerRequest request) {

        Customer existing = getCustomer(customerId);

        Customer updated = new Customer(
                existing.customerId(),
                request.fullName().trim(),
                normalizeEmail(request.email()),
                normalizeOptional(request.phone()),
                normalizeOptional(request.shippingAddress()),
                existing.status(),
                existing.createdAt(),
                nextUpdateTime(existing.updatedAt())
        );

        return saveUpdate(existing, updated);
    }

    public Customer updateCustomerStatus(
            String customerId,
            UpdateCustomerStatusRequest request) {

        Customer existing = getCustomer(customerId);

        Customer updated = new Customer(
                existing.customerId(),
                existing.fullName(),
                existing.email(),
                existing.phone(),
                existing.shippingAddress(),
                request.status(),
                existing.createdAt(),
                nextUpdateTime(existing.updatedAt())
        );

        return saveUpdate(existing, updated);
    }

    private Customer saveUpdate(
            Customer existing,
            Customer updated) {

        if (!customerRepository.update(existing, updated)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Customer was modified by another request. Please retry."
            );
        }

        return updated;
    }

    private String normalizeEmail(String email) {

        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private Instant nextUpdateTime(Instant previous) {

        Instant now = Instant.now();

        return now.isAfter(previous)
                ? now
                : previous.plusNanos(1);
    }
}
