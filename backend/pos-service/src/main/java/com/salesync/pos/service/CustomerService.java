package com.salesync.pos.service;

import com.salesync.common.dto.CustomerRequest;
import com.salesync.common.dto.CustomerResponse;
import com.salesync.pos.domain.Customer;
import com.salesync.pos.repository.CustomerRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final PosMapper posMapper;

    public CustomerService(CustomerRepository customerRepository, PosMapper posMapper) {
        this.customerRepository = customerRepository;
        this.posMapper = posMapper;
    }

    public List<CustomerResponse> listCustomers() {
        return customerRepository.findAllByOrderByNameAsc().stream()
                .map(posMapper::toCustomerResponse)
                .toList();
    }

    @Transactional
    public CustomerResponse createCustomer(CustomerRequest request) {
        Customer customer = new Customer();
        customer.setName(request.name().trim());
        customer.setPhone(request.phone());
        customer.setEmail(request.email());
        customer.setCreditBalance(request.creditBalance() != null ? request.creditBalance() : BigDecimal.ZERO);
        return posMapper.toCustomerResponse(customerRepository.save(customer));
    }

    public Customer requireCustomer(Long customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found"));
    }
}
