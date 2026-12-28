package com.lumine.inventory;

import com.lumine.inventory.model.Inventory;
import com.lumine.inventory.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InventoryReservationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryRepository inventoryRepository;

    @BeforeEach
    void setUp() {
        inventoryRepository.deleteAll();
        inventoryRepository.save(new Inventory(null, "phone", 10));
        inventoryRepository.save(new Inventory(null, "sold_out", 0));
    }

    @Test
    void shouldReduceStockWhenReserved() throws Exception {
        reserve("[{\"skuCode\":\"phone\",\"quantity\":4}]").andExpect(status().isNoContent());

        assertThat(stockOf("phone")).isEqualTo(6);
    }

    @Test
    void shouldRejectMoreThanAvailable() throws Exception {
        reserve("[{\"skuCode\":\"phone\",\"quantity\":11}]")
                .andExpect(status().isConflict())
                .andExpect(content().string("Not enough stock for phone"));

        assertThat(stockOf("phone")).isEqualTo(10);
    }

    @Test
    void shouldReserveNothingWhenOneItemFails() throws Exception {
        reserve("[{\"skuCode\":\"phone\",\"quantity\":1},{\"skuCode\":\"sold_out\",\"quantity\":1}]")
                .andExpect(status().isConflict());

        assertThat(stockOf("phone")).isEqualTo(10);
    }

    @Test
    void shouldRejectNegativeQuantity() throws Exception {
        reserve("[{\"skuCode\":\"phone\",\"quantity\":-5}]").andExpect(status().isBadRequest());

        assertThat(stockOf("phone")).isEqualTo(10);
    }

    @Test
    void shouldReportStockFromQuantity() throws Exception {
        mockMvc.perform(get("/api/inventory/phone")).andExpect(content().string("true"));
        mockMvc.perform(get("/api/inventory/sold_out")).andExpect(content().string("false"));
        mockMvc.perform(get("/api/inventory/unknown")).andExpect(content().string("false"));
    }

    private ResultActions reserve(String json) throws Exception {
        return mockMvc.perform(post("/api/inventory/reserve")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private int stockOf(String skuCode) {
        return inventoryRepository.findBySkuCode(skuCode).orElseThrow().getQuantity();
    }
}
