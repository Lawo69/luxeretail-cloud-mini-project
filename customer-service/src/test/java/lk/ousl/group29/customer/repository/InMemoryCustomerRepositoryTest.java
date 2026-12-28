package lk.ousl.group29.customer.repository;

import lk.ousl.group29.customer.model.Customer;
import lk.ousl.group29.customer.model.CustomerStatus;
import lk.ousl.group29.customer.exception.DuplicateCustomerException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryCustomerRepositoryTest {

    private InMemoryCustomerRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryCustomerRepository();
    }

    private Customer sampleCustomer(String id, String email) {

        Instant now = Instant.now();

        return new Customer(
                id,
                "John Silva",
                email,
                "0771234567",
                "Colombo, Sri Lanka",
                CustomerStatus.ACTIVE,
                now,
                now
        );
    }

    @Test
    void shouldCreateCustomer() {

        Customer customer = sampleCustomer(
                "C001", "john@example.com");

        Customer saved = repository.create(customer);

        assertNotNull(saved);
        assertEquals("C001", saved.customerId());
        assertEquals("john@example.com", saved.email());
    }

    @Test
    void shouldFindCustomerById() {

        Customer customer = sampleCustomer(
                "C001", "john@example.com");

        repository.create(customer);

        assertTrue(repository.findById("C001").isPresent());
    }

    @Test
    void shouldReturnEmptyWhenCustomerNotFound() {

        assertTrue(repository.findById("INVALID").isEmpty());
    }

    @Test
    void shouldRejectDuplicateEmail() {

        repository.create(
                sampleCustomer("C001", "john@example.com"));

        assertThrows(
                DuplicateCustomerException.class,
                () -> repository.create(
                        sampleCustomer("C002", "john@example.com"))
        );
    }

    @Test
    void shouldReturnCustomers() {

        repository.create(
                sampleCustomer("C001", "john@example.com"));

        repository.create(
                sampleCustomer("C002", "jane@example.com"));

        var page = repository.findPage(20, null);

        assertEquals(2, page.customers().size());
    }
}