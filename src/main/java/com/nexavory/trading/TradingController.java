package com.nexavory.trading;

import com.nexavory.market.MarketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/trading")
public class TradingController {
    private final MarketService market;
    private final TradingService trading;
    public TradingController(MarketService market, TradingService trading) { this.market=market; this.trading=trading; }
    public record Buy(@NotNull UUID walletId, @NotBlank String coinId, @NotNull @Positive @Digits(integer=7,fraction=2) BigDecimal usdAmount) {}
    public record Sell(@NotNull UUID walletId, @NotBlank String coinId, @NotNull @Positive @Digits(integer=20,fraction=8) BigDecimal quantity) {}
    @PostMapping("/buy") public TradingService.Trade buy(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Buy request) {
        return trading.execute(UUID.fromString(jwt.getSubject()),request.walletId(),market.quote(request.coinId()),"BUY",request.usdAmount());
    }
    @PostMapping("/sell") public TradingService.Trade sell(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Sell request) {
        return trading.execute(UUID.fromString(jwt.getSubject()),request.walletId(),market.quote(request.coinId()),"SELL",request.quantity());
    }
    @GetMapping("/history") public TradingService.History history(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        return trading.history(UUID.fromString(jwt.getSubject()),page,size);
    }
    @GetMapping("/positions") public List<TradingService.Position> positions(@AuthenticationPrincipal Jwt jwt) {
        return trading.positions(UUID.fromString(jwt.getSubject()));
    }
}
