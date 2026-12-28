package lk.ousl.group29.customer.repository;

import lk.ousl.group29.customer.model.Customer;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository {

    Customer create(Customer customer);

    Optional<Customer> findById(String customerId);

    CustomerPage findPage(int limit, String cursor);

    boolean update(Customer expected, Customer updated);

    record CustomerPage(
            List<Customer> customers,
            String nextCursor
    ) {
    }
}