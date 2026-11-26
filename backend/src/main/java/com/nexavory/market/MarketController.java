package com.nexavory.market;

import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/market")
public class MarketController {
    private final MarketService market;
    public MarketController(MarketService market) { this.market = market; }
    @GetMapping("/prices") public List<CoinPrice> prices() { return market.prices(); }
    @GetMapping("/chart/{coinId}") public MarketService.Chart chart(@PathVariable String coinId, @RequestParam(defaultValue="7") int days) {
        return market.chart(coinId, days);
    }
}
