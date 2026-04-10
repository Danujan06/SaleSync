package com.salesync.inventory.service;

import com.salesync.common.dto.SupplierRequest;
import com.salesync.common.dto.SupplierResponse;
import com.salesync.inventory.domain.Supplier;
import com.salesync.inventory.repository.SupplierRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final InventoryMapper inventoryMapper;

    public SupplierService(SupplierRepository supplierRepository, InventoryMapper inventoryMapper) {
        this.supplierRepository = supplierRepository;
        this.inventoryMapper = inventoryMapper;
    }

    public List<SupplierResponse> listSuppliers() {
        return supplierRepository.findAll().stream()
                .map(inventoryMapper::toSupplierResponse)
                .toList();
    }

    @Transactional
    public SupplierResponse createSupplier(SupplierRequest request) {
        Supplier supplier = new Supplier();
        supplier.setName(request.name().trim());
        supplier.setPhone(request.phone());
        supplier.setEmail(request.email());
        supplier.setAddress(request.address());
        return inventoryMapper.toSupplierResponse(supplierRepository.save(supplier));
    }

    public Supplier requireSupplier(Long supplierId) {
        return supplierRepository.findById(supplierId)
                .orElseThrow(() -> new EntityNotFoundException("Supplier not found"));
    }
}
