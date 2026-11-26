package com.nexavory.trading;

import com.nexavory.market.*;
import com.nexavory.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.*;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/portfolio")
public class PortfolioController {
    private final TradingService trading;
    private final MarketService market;
    public PortfolioController(TradingService trading, MarketService market) { this.trading=trading; this.market=market; }
    public record Asset(String coinId, BigDecimal quantity, BigDecimal costBasis, BigDecimal price, BigDecimal valueUsd, BigDecimal unrealizedPnl, Instant lastUpdated) {}
    public record Portfolio(String currency, BigDecimal totalValue, BigDecimal totalCost, BigDecimal unrealizedPnl, List<Asset> assets) {}
    @GetMapping public Portfolio portfolio(@AuthenticationPrincipal Jwt jwt) {
        var positions=trading.positions(UUID.fromString(jwt.getSubject()));
        if (positions.isEmpty()) return new Portfolio("USD",BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,List.of());
        var quotes=market.prices().stream().collect(Collectors.toMap(CoinPrice::id,Function.identity()));
        var assets=positions.stream().map(p -> {
            var q=quotes.get(p.coinId());
            if(q==null || q.lastUpdated()==null || q.lastUpdated().isBefore(Instant.now().minusSeconds(600))) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Portfolio quote unavailable");
            var value=p.quantity().multiply(q.price()).setScale(2,RoundingMode.HALF_UP);
            return new Asset(p.coinId(),p.quantity(),p.costBasis(),q.price(),value,value.subtract(p.costBasis()),q.lastUpdated());
        }).toList();
        var value=assets.stream().map(Asset::valueUsd).reduce(BigDecimal.ZERO,BigDecimal::add);
        var cost=assets.stream().map(Asset::costBasis).reduce(BigDecimal.ZERO,BigDecimal::add);
        return new Portfolio("USD",value,cost,value.subtract(cost),assets);
    }
}
