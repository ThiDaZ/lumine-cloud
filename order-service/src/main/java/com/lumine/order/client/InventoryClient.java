package com.lumine.order.client;

import com.lumine.order.dto.StockRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

//must match the name in Eureka
@FeignClient(name = "inventory-service")
public interface InventoryClient {

    // answers 409 when any item does not have enough stock
    @PostMapping("/api/inventory/reserve")
    void reserveStock(@RequestBody List<StockRequest> items);
}
