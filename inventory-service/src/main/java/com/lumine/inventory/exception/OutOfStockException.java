package com.lumine.inventory.exception;

public class OutOfStockException extends RuntimeException {

    public OutOfStockException(String skuCode) {
        super("Not enough stock for " + skuCode);
    }
}
