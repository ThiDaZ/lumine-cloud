package com.lumine.inventory.service;

import com.lumine.inventory.dto.StockRequest;
import com.lumine.inventory.exception.OutOfStockException;
import com.lumine.inventory.repository.InventoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;

    @Transactional(readOnly = true)
    public boolean isInStock(String skuCode) {
        return inventoryRepository.findBySkuCode(skuCode)
                .filter(inventory -> inventory.getQuantity() > 0)
                .isPresent();
    }

    /**
     * Reserves every item or none: one failure rolls back the whole request
     */
    @Transactional
    public void reserve(List<StockRequest> items) {
        // always lock rows in the same order so parallel orders cannot deadlock
        items.stream()
                .sorted(Comparator.comparing(StockRequest::skuCode))
                .forEach(item -> {
                    if (inventoryRepository.reduceStock(item.skuCode(), item.quantity()) == 0) {
                        throw new OutOfStockException(item.skuCode());
                    }
                });
    }
}
