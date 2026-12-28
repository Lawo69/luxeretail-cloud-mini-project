package lk.ousl.group29.customer.service;

import lk.ousl.group29.customer.dto.CreateCustomerRequest;
import lk.ousl.group29.customer.dto.UpdateCustomerRequest;
import lk.ousl.group29.customer.exception.CustomerNotFoundException;
import lk.ousl.group29.customer.exception.DuplicateCustomerException;
import lk.ousl.group29.customer.model.Customer;
import lk.ousl.group29.customer.model.CustomerStatus;
import lk.ousl.group29.customer.repository.InMemoryCustomerRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CustomerServiceTest {

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(
                new InMemoryCustomerRepository());
    }

    private CreateCustomerRequest sampleRequest() {
        return new CreateCustomerRequest(
                "John Silva",
                "john@example.com",
                "0771234567",
                "Colombo, Sri Lanka"
        );
    }

    @Test
    void shouldCreateCustomer() {

        Customer customer =
                customerService.createCustomer(sampleRequest());

        assertNotNull(customer.customerId());
        assertEquals("John Silva", customer.fullName());
        assertEquals("john@example.com", customer.email());
        assertEquals(CustomerStatus.ACTIVE, customer.status());
        assertNotNull(customer.createdAt());
    }

    @Test
    void shouldNormalizeEmail() {

        CreateCustomerRequest request =
                new CreateCustomerRequest(
                        "John Silva",
                        "JOHN@EXAMPLE.COM",
                        "0771234567",
                        "Colombo"
                );

        Customer customer =
                customerService.createCustomer(request);

        assertEquals("john@example.com", customer.email());
    }

    @Test
    void shouldRejectDuplicateEmail() {

        customerService.createCustomer(sampleRequest());

        assertThrows(
                DuplicateCustomerException.class,
                () -> customerService.createCustomer(sampleRequest())
        );
    }

    @Test
    void shouldUpdateCustomer() {

        Customer customer =
                customerService.createCustomer(sampleRequest());

        UpdateCustomerRequest request =
                new UpdateCustomerRequest(
                        "John Silva Updated",
                        "john@example.com",
                        "0711234567",
                        "Negombo, Sri Lanka"
                );

        Customer updated = customerService.updateCustomer(
                customer.customerId(), request);

        assertEquals("John Silva Updated", updated.fullName());
        assertEquals("0711234567", updated.phone());
        assertEquals("Negombo, Sri Lanka", updated.shippingAddress());
        assertEquals(customer.customerId(), updated.customerId());
    }

    @Test
    void shouldRejectUpdateForMissingCustomer() {

        UpdateCustomerRequest request =
                new UpdateCustomerRequest(
                        "John Silva",
                        "john@example.com",
                        "0771234567",
                        "Colombo"
                );

        assertThrows(
                CustomerNotFoundException.class,
                () -> customerService.updateCustomer(
                        "INVALID-ID", request)
        );
    }
}