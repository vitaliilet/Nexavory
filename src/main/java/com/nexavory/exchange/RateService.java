package com.nexavory.exchange;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nexavory.common.ApiException;
import com.nexavory.wallet.Currency;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import java.math.*;
import java.net.http.HttpClient;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class RateService {
    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Row(String cc, @JsonProperty("rate_per_unit") BigDecimal rate, String exchangedate) {}
    public record Rates(Map<Currency,BigDecimal> uahPerUnit, LocalDate date, String source) {}
    private final RestClient client;
    private Rates cached;
    private Instant expires=Instant.EPOCH;
    public RateService() {
        var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        client=RestClient.builder().baseUrl("https://bank.gov.ua").requestFactory(factory).build();
    }
    public synchronized Rates rates() {
        var today=LocalDate.now(ZoneId.of("Europe/Kyiv"));
        if(cached!=null && cached.date().equals(today) && Instant.now().isBefore(expires)) return cached;
        String day=today.format(DateTimeFormatter.BASIC_ISO_DATE);
        try {
            var rows=client.get().uri(b->b.path("/NBU_Exchange/exchange_site").queryParam("start",day).queryParam("end",day).queryParam("json").build()).retrieve().body(Row[].class);
            var map=new EnumMap<Currency,BigDecimal>(Currency.class);
            map.put(Currency.UAH,BigDecimal.ONE);
            if(rows!=null) for(var row:rows) if(row!=null && ("USD".equals(row.cc())||"EUR".equals(row.cc())) && row.rate()!=null && row.rate().signum()>0 && today.format(DateTimeFormatter.ofPattern("dd.MM.uuuu")).equals(row.exchangedate())) map.put(Currency.valueOf(row.cc()),row.rate());
            if(map.size()!=3) throw unavailable();
            cached=new Rates(Map.copyOf(map),today,"NBU"); expires=Instant.now().plusSeconds(900); return cached;
        } catch(RestClientException ex) { throw unavailable(); }
    }
    public static BigDecimal cross(Rates rates,Currency from,Currency to) {
        return rates.uahPerUnit().get(from).divide(rates.uahPerUnit().get(to),12,RoundingMode.HALF_UP);
    }
    private static ApiException unavailable(){return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"NBU rates unavailable");}
}
