package com.example.app;

import java.math.BigDecimal;
import java.time.Instant;

public record Order(String id, String customerEmail, BigDecimal total, OrderStatus status, Instant placedAt) {
}
