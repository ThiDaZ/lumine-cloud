package com.lumine.order.service;

import com.lumine.order.client.InventoryClient;
import com.lumine.order.dto.OrderLineItemsDto;
import com.lumine.order.dto.OrderRequest;
import com.lumine.order.dto.StockRequest;
import com.lumine.order.event.OrderPlacedEvent;
import com.lumine.order.exception.OutOfStockException;
import com.lumine.order.model.Order;
import com.lumine.order.model.OrderLineItems;
import com.lumine.order.repository.OrderRepository;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Places order if all products are in stock
     */
    @CircuitBreaker(name = "inventory", fallbackMethod = "fallbackMethod")
    public String placeOrder(OrderRequest orderRequest){
        Order order = new Order();
        order.setOrderNumber(UUID.randomUUID().toString());

        List<OrderLineItems> orderLineItems = orderRequest.orderLineItemsDtoList()
                .stream()
                .map(this::mapToDto)
                .toList();

        order.setOrderLineItemsList(orderLineItems);

        // save first: if the stock is refused, the exception rolls the order back
        orderRepository.save(order);
        reserveStock(orderLineItems);

        eventPublisher.publishEvent(new OrderPlacedEvent(order.getOrderNumber()));
        return "Order placed Successfully";
    }

    /**
     * Out of stock is a normal answer from a healthy service, so pass it on.
     * It is also listed under ignoreExceptions, so it does not open the circuit breaker.
     */
    public String fallbackMethod(OrderRequest orderRequest, OutOfStockException exception){
        throw exception;
    }

    /**
     * This method runs if the inventory service is down
     */
    public String fallbackMethod(OrderRequest orderRequest, RuntimeException runtimeException){
        log.error("Cannot place order executing fallback logic", runtimeException);
        return "Oops! Something went wrong, please order after some time!";
    }

    private void reserveStock(List<OrderLineItems> items){
        try {
            inventoryClient.reserveStock(items.stream()
                    .map(item -> new StockRequest(item.getSkuCode(), item.getQuantity()))
                    .toList());
        } catch (FeignException.Conflict conflict) {
            throw new OutOfStockException(conflict.contentUTF8());
        }
    }

    private OrderLineItems mapToDto(OrderLineItemsDto orderLineItemsDto){
        OrderLineItems orderLineItems = new OrderLineItems();
        orderLineItems.setPrice(orderLineItemsDto.price());
        orderLineItems.setQuantity(orderLineItemsDto.quantity());
        orderLineItems.setSkuCode(orderLineItemsDto.skuCode());
        return orderLineItems;
    }

}
