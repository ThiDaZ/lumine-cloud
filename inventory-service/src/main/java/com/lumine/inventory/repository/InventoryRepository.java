package com.lumine.inventory.repository;

import com.lumine.inventory.model.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {
    Optional<Inventory> findBySkuCode(String skuCode);

    /**
     * Checks and reduces stock in one statement, so two orders cannot take the same item.
     * Returns 0 when the product is unknown or does not have enough stock.
     */
    @Modifying
    @Query("update Inventory i set i.quantity = i.quantity - :quantity " +
            "where i.skuCode = :skuCode and i.quantity >= :quantity")
    int reduceStock(String skuCode, int quantity);
}
