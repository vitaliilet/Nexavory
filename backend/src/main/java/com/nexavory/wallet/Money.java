package com.nexavory.wallet;
import java.math.BigDecimal;
import com.nexavory.common.ApiException;
import org.springframework.http.HttpStatus;
public final class Money {
 private Money(){}
 public static void validate(BigDecimal amount){if(amount==null || amount.signum()<=0 || amount.scale()>2 || amount.compareTo(new BigDecimal("1000000.00"))>0)throw new ApiException(HttpStatus.BAD_REQUEST,"Amount must be positive, at most 1000000, with at most 2 decimals");}
}
