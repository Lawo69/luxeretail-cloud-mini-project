package lk.ousl.group29.customer.repository;

import lk.ousl.group29.customer.exception.DuplicateCustomerException;
import lk.ousl.group29.customer.model.Customer;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Profile("local")
public class InMemoryCustomerRepository implements CustomerRepository {

    private final Map<String, Customer> customers = new HashMap<>();

    @Override
    public synchronized Customer create(Customer customer) {

        validateUniqueEmail(
                customer.email(),
                customer.customerId()
        );

        if (customers.containsKey(customer.customerId())) {
            throw new IllegalStateException(
                    "Customer ID already exists"
            );
        }

        customers.put(customer.customerId(), customer);

        return customer;
    }

    @Override
    public synchronized Optional<Customer> findById(
            String customerId) {

        return Optional.ofNullable(
                customers.get(customerId)
        );
    }

    @Override
    public synchronized CustomerPage findPage(
            int limit, String cursor) {

        List<Customer> results = customers.values()
                .stream()
                .sorted(Comparator.comparing(Customer::customerId))
                .filter(customer -> cursor == null
                        || customer.customerId().compareTo(cursor) > 0)
                .limit(limit + 1L)
                .toList();

        boolean hasMore = results.size() > limit;

        List<Customer> page = hasMore
                ? List.copyOf(results.subList(0, limit))
                : results;

        String nextCursor = hasMore
                ? page.getLast().customerId()
                : null;

        return new CustomerPage(page, nextCursor);
    }

    @Override
    public synchronized boolean update(
            Customer expected,
            Customer updated) {

        Customer current = customers.get(
                expected.customerId()
        );

        if (current == null || !current.equals(expected)) {
            return false;
        }

        if (!expected.customerId().equals(updated.customerId())) {
            throw new IllegalArgumentException(
                    "Customer ID cannot be changed"
            );
        }

        validateUniqueEmail(
                updated.email(),
                updated.customerId()
        );

        customers.put(updated.customerId(), updated);

        return true;
    }

    private void validateUniqueEmail(
            String email,
            String customerId) {

        boolean duplicate = customers.values()
                .stream()
                .anyMatch(customer ->
                        customer.email().equalsIgnoreCase(email)
                        && !customer.customerId().equals(customerId)
                );

        if (duplicate) {
            throw new DuplicateCustomerException();
        }
    }
}