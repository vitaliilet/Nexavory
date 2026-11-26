package com.nexavory.trading;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import com.nexavory.common.ApiException;
import static org.junit.jupiter.api.Assertions.*;
class TradeMathTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }
    @Test void buyRoundsQuantityDown() { assertEquals(n("0.00166666"), TradeMath.quantity(n("100"),n("60000"))); }
    @Test void sellRoundsCashDown() { assertEquals(n("99.99"), TradeMath.proceeds(n("0.00166666"),n("60000"))); }
    @Test void releasesAllBasisOnFinalSale() { assertEquals(n("12.12345678"),TradeMath.releasedCost(n("12.12345678"),n("0.123"),n("0.123"))); }
    @Test void proportionalCost() { assertEquals(n("25.00000000"),TradeMath.releasedCost(n("100"),n("4"),n("1"))); }
    @Test void rejectsDust() { assertThrows(ApiException.class,()->TradeMath.proceeds(n("0.00000001"),n("1"))); }
}
