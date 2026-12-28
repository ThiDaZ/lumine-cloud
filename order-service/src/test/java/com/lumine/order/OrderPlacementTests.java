package com.lumine.order;

import com.lumine.order.client.InventoryClient;
import com.lumine.order.event.OrderPlacedEvent;
import com.lumine.order.repository.OrderRepository;
import feign.FeignException;
import feign.Request;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OrderPlacementTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockitoBean
    private InventoryClient inventoryClient;

    @MockitoBean
    private KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        circuitBreakerRegistry.circuitBreaker("inventory").reset();
    }

    @Test
    void shouldSaveOrderAndPublishEvent() throws Exception {
        placeOrder(2).andExpect(status().isCreated());

        assertThat(orderRepository.count()).isEqualTo(1);
        verify(kafkaTemplate).send(eq("notificationTopic"), any(OrderPlacedEvent.class));
    }

    @Test
    void shouldRejectOutOfStockOrderWithoutSavingIt() throws Exception {
        doThrow(outOfStock()).when(inventoryClient).reserveStock(anyList());

        placeOrder(2)
                .andExpect(status().isConflict())
                .andExpect(content().string("Not enough stock for phone"));

        assertThat(orderRepository.count()).isZero();
        verify(kafkaTemplate, never()).send(any(), any());
    }

    @Test
    void shouldStillAcceptOrdersAfterManyOutOfStockOrders() throws Exception {
        doThrow(outOfStock()).when(inventoryClient).reserveStock(anyList());
        for (int i = 0; i < 10; i++) {
            placeOrder(2).andExpect(status().isConflict());
        }

        doNothing().when(inventoryClient).reserveStock(anyList());
        placeOrder(2).andExpect(status().isCreated());
    }

    @Test
    void shouldStopCallingInventoryWhenItKeepsFailing() throws Exception {
        doThrow(new IllegalStateException("inventory is down")).when(inventoryClient).reserveStock(anyList());
        for (int i = 0; i < 8; i++) {
            placeOrder(2).andExpect(status().isServiceUnavailable());
        }

        // the breaker opens after 5 calls, so the last 3 never reach inventory
        verify(inventoryClient, times(5)).reserveStock(anyList());
        assertThat(orderRepository.count()).isZero();
    }

    @Test
    void shouldRejectInvalidQuantity() throws Exception {
        placeOrder(-1).andExpect(status().isBadRequest());

        verify(inventoryClient, never()).reserveStock(anyList());
    }

    private ResultActions placeOrder(int quantity) throws Exception {
        return mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"orderLineItemsDtoList":[{"skuCode":"phone","price":10,"quantity":%d}]}
                        """.formatted(quantity)));
    }

    private FeignException.Conflict outOfStock() {
        Request request = Request.create(Request.HttpMethod.POST, "/api/inventory/reserve",
                Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.Conflict("conflict", request,
                "Not enough stock for phone".getBytes(StandardCharsets.UTF_8), Map.of());
    }
}
