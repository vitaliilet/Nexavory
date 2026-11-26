package com.nexavory.wallet;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.UUID;
import com.nexavory.common.ApiException;
import static org.junit.jupiter.api.Assertions.*;
class WalletTest {
 private Wallet wallet(){return new Wallet(UUID.randomUUID(),Currency.USD);}
 @Test void creditsAndDebitsExactly(){var w=wallet();w.credit(new BigDecimal("100.10"));w.debit(new BigDecimal("20.05"));assertEquals(new BigDecimal("80.05"),w.getBalance());}
 @Test void insufficientFundsLeaveBalanceUnchanged(){var w=wallet();w.credit(new BigDecimal("100.00"));assertThrows(ApiException.class,()->w.debit(new BigDecimal("100.01")));assertEquals(new BigDecimal("100.00"),w.getBalance());}
 @Test void invalidAmountsRejected(){var w=wallet();for(String amount:new String[]{"0","-1","0.001","1000000.01"})assertThrows(ApiException.class,()->w.credit(new BigDecimal(amount)));}
}
