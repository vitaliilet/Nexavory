package com.nexavory.market;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.nexavory.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.*;
import java.util.*;

@Service
public class    MarketService {
    private static final List<String> IDS = List.of("bitcoin", "ethereum", "solana", "binancecoin", "ripple", "dogecoin");
    private final RestClient client;
    private final String key;
    private Entry<List<CoinPrice>> prices;
    private final Map<String, Entry<Chart>> charts = new HashMap<>();
    private Instant retryAfter = Instant.EPOCH;
    private record Entry<T>(T value, Instant until) {
        boolean fresh() { return Instant.now().isBefore(until); }
    }
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MarketRow(String id, String symbol, String name, String image,
                            @JsonProperty("current_price") BigDecimal price,
                            @JsonProperty("price_change_percentage_24h") BigDecimal change24h,
                            @JsonProperty("market_cap") BigDecimal marketCap,
                            @JsonProperty("last_updated") Instant lastUpdated) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawChart(List<List<BigDecimal>> prices) {}
    public record Point(long timestamp, BigDecimal price) {}
    public record Chart(String coinId, int days, String currency, List<Point> prices) {}

    public MarketService(@Value("${app.coingecko-api-key:}") String key) {
        this.key = key;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().baseUrl("https://api.coingecko.com/api/v3")
                .requestFactory(factory).defaultHeader("x-cg-demo-api-key", key).build();
    }
    public static void validateCoin(String id) {
        if (id == null || !IDS.contains(id)) throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported coin");
    }
    public synchronized List<CoinPrice> prices() {
        if (prices != null && prices.fresh()) return prices.value();
        checkReady();
        try {
            var rows = client.get().uri(b -> b.path("/coins/markets").queryParam("vs_currency", "usd")
                    .queryParam("ids", String.join(",", IDS)).queryParam("per_page", 6).build())
                    .retrieve().body(MarketRow[].class);
            if (rows == null) throw unavailable();
            var result = Arrays.stream(rows).filter(r -> r != null && r.id() != null && IDS.contains(r.id()) && r.price() != null && r.price().signum() > 0)
                    .map(r -> new CoinPrice(r.id(), r.symbol(), r.name(), r.image(), r.price(), r.change24h(), r.marketCap(), r.lastUpdated())).toList();
            if (result.isEmpty()) throw unavailable();
            prices = new Entry<>(result, Instant.now().plusSeconds(120));
            return result;
        } catch (RestClientException e) { throw upstream(e); }
    }
    public CoinPrice quote(String coinId) {
        validateCoin(coinId);
        var quote = prices().stream().filter(p -> p.id().equals(coinId)).findFirst().orElseThrow(MarketService::unavailable);
        if (quote.lastUpdated() == null || quote.lastUpdated().isBefore(Instant.now().minusSeconds(600))) throw unavailable();
        return quote;
    }
    public synchronized Chart chart(String coinId, int days) {
        validateCoin(coinId);
        if (days != 1 && days != 7 && days != 30) throw new ApiException(HttpStatus.BAD_REQUEST, "Days must be 1, 7 or 30");
        String cacheKey = coinId + ":" + days;
        var cached = charts.get(cacheKey);
        if (cached != null && cached.fresh()) return cached.value();
        checkReady();
        try {
            var raw = client.get().uri(b -> b.path("/coins/{id}/market_chart").queryParam("vs_currency", "usd")
                    .queryParam("days", days).build(coinId)).retrieve().body(RawChart.class);
            if (raw == null || raw.prices() == null || raw.prices().isEmpty()) throw unavailable();
            var points = raw.prices().stream().filter(p -> p != null && p.size() >= 2 && p.get(0) != null && p.get(1) != null)
                    .map(p -> new Point(p.get(0).longValue(), p.get(1))).toList();
            if (points.isEmpty()) throw unavailable();
            var result = new Chart(coinId, days, "USD", points);
            charts.put(cacheKey, new Entry<>(result, Instant.now().plusSeconds(600)));
            return result;
        } catch (RestClientException e) { throw upstream(e); }
    }
    private void checkReady() {
        if (key.isBlank()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "COINGECKO_API_KEY is not configured");
        if (Instant.now().isBefore(retryAfter)) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Market provider cooling down; retry later");
    }
    private ApiException upstream(RestClientException e) {
        if (e instanceof RestClientResponseException r && r.getStatusCode().value() == 429) retryAfter = Instant.now().plusSeconds(60);
        return unavailable();
    }
    private static ApiException unavailable() { return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Market data unavailable; check API key, quota or retry later"); }
}
