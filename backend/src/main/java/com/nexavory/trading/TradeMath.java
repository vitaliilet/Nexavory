package com.nexavory.trading;

import com.nexavory.common.ApiException;
import org.springframework.http.HttpStatus;
import java.math.*;

public final class TradeMath {
    private TradeMath() {}
    public static BigDecimal quantity(BigDecimal usd, BigDecimal price) {
        if (price == null || price.signum() <= 0) throw invalid();
        BigDecimal quantity = usd.divide(price, 8, RoundingMode.DOWN);
        if (quantity.signum() <= 0) throw invalid();
        return quantity;
    }
    public static BigDecimal proceeds(BigDecimal quantity, BigDecimal price) {
        if (quantity == null || quantity.signum() <= 0 || quantity.scale() > 8 || price == null || price.signum() <= 0) throw invalid();
        BigDecimal amount = quantity.multiply(price).setScale(2, RoundingMode.DOWN);
        if (amount.signum() <= 0) throw invalid();
        return amount;
    }
    public static BigDecimal releasedCost(BigDecimal cost, BigDecimal held, BigDecimal sold) {
        if (sold.signum() <= 0 || held.compareTo(sold) < 0) throw invalid();
        return held.compareTo(sold) == 0 ? cost : cost.multiply(sold).divide(held, 8, RoundingMode.DOWN);
    }
    private static ApiException invalid() { return new ApiException(HttpStatus.BAD_REQUEST, "Invalid trade or amount too small"); }
}
