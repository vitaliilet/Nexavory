package com.nexavory.automation;
import com.nexavory.exchange.*;
import com.nexavory.wallet.Currency;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class AutomationMathTest {
    private BigDecimal n(String s){return new BigDecimal(s);}
    @Test void buyLimit(){assertTrue(OrderService.matches("BUY",n("99"),n("100")));assertTrue(OrderService.matches("BUY",n("100"),n("100")));assertFalse(OrderService.matches("BUY",n("101"),n("100")));}
    @Test void sellLimit(){assertTrue(OrderService.matches("SELL",n("101"),n("100")));assertTrue(OrderService.matches("SELL",n("100"),n("100")));assertFalse(OrderService.matches("SELL",n("99"),n("100")));}
    @Test void alertThresholds(){assertTrue(AlertService.matches("ABOVE",n("100"),n("100")));assertTrue(AlertService.matches("BELOW",n("99"),n("100")));assertFalse(AlertService.matches("BELOW",n("101"),n("100")));}
    @Test void exchangeCrossRate(){var rates=new RateService.Rates(Map.of(Currency.USD,n("40"),Currency.EUR,n("50"),Currency.UAH,n("1")),LocalDate.of(2026,1,1),"test");assertEquals(n("80.00"),ExchangeService.received(n("100"),RateService.cross(rates,Currency.USD,Currency.EUR)));}
    @Test void roundsDown(){assertEquals(n("1.23"),ExchangeService.received(n("1"),n("1.239")));}
}
