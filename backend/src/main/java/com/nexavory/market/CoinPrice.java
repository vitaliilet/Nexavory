package com.nexavory.market;

import java.math.BigDecimal;
import java.time.Instant;

public record CoinPrice(String id, String symbol, String name, String image,
                        BigDecimal price, BigDecimal change24h, BigDecimal marketCap,
                        Instant lastUpdated) {}
