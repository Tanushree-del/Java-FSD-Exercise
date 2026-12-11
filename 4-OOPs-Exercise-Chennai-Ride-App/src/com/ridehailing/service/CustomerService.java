package com.ridehailing.service;

import com.ridehailing.model.user.Customer;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class CustomerService {
    private final Map<String, Customer> customers = new LinkedHashMap<>();

    public void register(Customer customer) {
        Objects.requireNonNull(customer, "Customer cannot be null");
        customers.put(customer.getId(), customer);
    }

    public Customer getById(String id) {
        Customer c = customers.get(id);
        if (c == null) {
            throw new IllegalArgumentException("Customer not found: " + id);
        }
        return c;
    }

    public Collection<Customer> getAll() {
        return Collections.unmodifiableCollection(customers.values());
    }
}
