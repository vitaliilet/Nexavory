package com.nexavory.automation;
import com.nexavory.common.ApiException;
import com.nexavory.market.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.LoggerFactory;
import java.util.*;
import java.time.Instant;
@Component
public class MarketScheduler {
    private final MarketService market;private final OrderService orders;private final AlertService alerts;
    private static final org.slf4j.Logger log=LoggerFactory.getLogger(MarketScheduler.class);
    public MarketScheduler(MarketService market,OrderService orders,AlertService alerts){this.market=market;this.orders=orders;this.alerts=alerts;}
    @Scheduled(fixedDelayString="${app.market-poll-ms:300000}",initialDelay=15000)
    public void poll(){
        var pending=orders.pending();var watches=alerts.pending();if(pending.isEmpty()&&watches.isEmpty())return;
        Map<String,CoinPrice> quotes=new HashMap<>();
        try{for(var q:market.prices())if(q.lastUpdated()!=null&&q.lastUpdated().isAfter(Instant.now().minusSeconds(600)))quotes.put(q.id(),q);}catch(ApiException e){log.warn("Market polling unavailable");return;}
        for(var p:pending){var q=quotes.get(p.coinId());if(q==null)continue;try{orders.fill(p,q);}catch(ApiException e){if(e.status.value()==400||e.status.value()==404||e.status.value()==409)orders.reject(p,e.getMessage());else log.warn("Order execution unavailable");}catch(RuntimeException e){log.warn("Order execution failed for {}",p.id());}}
        for(var p:watches){var q=quotes.get(p.coinId());if(q!=null)try{alerts.trigger(p,q);}catch(RuntimeException e){log.warn("Alert processing failed for {}",p.id());}}
    }
}
