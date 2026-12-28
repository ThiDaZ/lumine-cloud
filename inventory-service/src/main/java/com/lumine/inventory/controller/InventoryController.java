package com.lumine.inventory.controller;

import com.lumine.inventory.dto.StockRequest;
import com.lumine.inventory.exception.OutOfStockException;
import com.lumine.inventory.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.HttpStatus;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/{sku-code}")
    @ResponseStatus(HttpStatus.OK)
    public boolean isInStock(@PathVariable("sku-code") String skuCode){
        return inventoryService.isInStock(skuCode);
    }

    /**
     * Called by order-service. The gateway blocks this endpoint for outside clients.
     */
    @PostMapping("/reserve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reserve(@RequestBody List<@Valid StockRequest> items){
        inventoryService.reserve(items);
    }

    @ExceptionHandler(OutOfStockException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String handleOutOfStock(OutOfStockException exception){
        return exception.getMessage();
    }
}
