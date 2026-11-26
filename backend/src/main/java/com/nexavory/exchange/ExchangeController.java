package com.nexavory.exchange;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequestMapping("/api/exchange")
public class ExchangeController {
    private final RateService rates; private final ExchangeService exchange;
    public ExchangeController(RateService rates,ExchangeService exchange){this.rates=rates;this.exchange=exchange;}
    public record Request(@NotNull UUID fromWalletId,@NotNull UUID toWalletId,@NotNull @Positive @Digits(integer=7,fraction=2) BigDecimal amount){}
    @GetMapping("/rates") public RateService.Rates rates(){return rates.rates();}
    @PostMapping public ExchangeService.Exchange exchange(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Request r){return exchange.execute(UUID.fromString(jwt.getSubject()),r.fromWalletId(),r.toWalletId(),r.amount(),rates.rates());}
    @GetMapping("/history") public List<ExchangeService.Exchange> history(@AuthenticationPrincipal Jwt jwt){return exchange.history(UUID.fromString(jwt.getSubject()));}
}
