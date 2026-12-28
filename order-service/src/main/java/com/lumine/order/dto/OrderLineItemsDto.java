package com.lumine.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record OrderLineItemsDto(Long id, @NotBlank String skuCode, BigDecimal price,
                                @NotNull @Positive Integer quantity) {
}
