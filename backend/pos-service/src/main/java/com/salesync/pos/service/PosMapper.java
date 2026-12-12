package com.salesync.pos.service;

import com.salesync.common.dto.CustomerResponse;
import com.salesync.common.dto.TransactionItemResponse;
import com.salesync.common.dto.TransactionResponse;
import com.salesync.pos.domain.Customer;
import com.salesync.pos.domain.SaleTransaction;
import com.salesync.pos.domain.TransactionItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PosMapper {

    public CustomerResponse toCustomerResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getCreditBalance());
    }

    public TransactionResponse toTransactionResponse(SaleTransaction transaction) {
        List<TransactionItemResponse> items = transaction.getItems().stream()
                .map(this::toTransactionItemResponse)
                .toList();

        return new TransactionResponse(
                transaction.getId(),
                transaction.getBranch().getId(),
                transaction.getBranch().getName(),
                transaction.getCashier().getId(),
                transaction.getCashier().getFullName(),
                transaction.getCustomer() != null ? transaction.getCustomer().getId() : null,
                transaction.getCustomer() != null ? transaction.getCustomer().getName() : null,
                transaction.getReferenceNumber(),
                transaction.getSubtotal(),
                transaction.getDiscount(),
                transaction.getTax(),
                transaction.getTotal(),
                transaction.getPaymentMethod().name(),
                transaction.getStatus().name(),
                transaction.getCreatedAt(),
                items);
    }

    private TransactionItemResponse toTransactionItemResponse(TransactionItem item) {
        return new TransactionItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getName(),
                item.getQuantity(),
                item.getReturnedQuantity(),
                item.getUnitPrice(),
                item.getDiscount(),
                item.getLineTotal());
    }
}

