package com.nexavory.card;
import com.nexavory.common.ApiException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class CardLimitTest {
    @Test void exactLimitAllowed(){assertDoesNotThrow(()->CardService.checkLimit(new BigDecimal("75"),new BigDecimal("25"),new BigDecimal("100")));}
    @Test void aboveLimitRejected(){assertThrows(ApiException.class,()->CardService.checkLimit(new BigDecimal("75"),new BigDecimal("25.01"),new BigDecimal("100")));}
}
