package com.nexavory.automation;
import com.nexavory.common.ApiException;
import com.nexavory.market.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;
import java.time.Instant;
import java.sql.*;
@Service
public class AlertService {
    private final JdbcTemplate jdbc;private final NotificationService notices;
    public AlertService(JdbcTemplate jdbc,NotificationService notices){this.jdbc=jdbc;this.notices=notices;}
    public record Alert(UUID id,String coinId,String direction,BigDecimal targetPrice,String status,Instant createdAt){}
    public record Pending(UUID id,UUID userId,String coinId,String direction,BigDecimal target){}
    private Alert map(ResultSet r,int i)throws SQLException{return new Alert(r.getObject("id",UUID.class),r.getString("coin_id"),r.getString("direction"),r.getBigDecimal("target_price"),r.getString("status"),r.getTimestamp("created_at").toInstant());}
    @Transactional public Alert create(UUID user,String coin,String direction,BigDecimal target){MarketService.validateCoin(coin);UUID id=UUID.randomUUID();jdbc.update("INSERT INTO price_alerts(id,user_id,coin_id,direction,target_price,status) VALUES (?,?,?,?,?,'OPEN')",id,user,coin,direction,target);return jdbc.query("SELECT * FROM price_alerts WHERE id=?",this::map,id).getFirst();}
    public List<Alert> list(UUID user){return jdbc.query("SELECT * FROM price_alerts WHERE user_id=? ORDER BY created_at DESC LIMIT 100",this::map,user);}
    public List<Pending> pending(){return jdbc.query("SELECT * FROM price_alerts WHERE status='OPEN' ORDER BY created_at",(r,i)->new Pending(r.getObject("id",UUID.class),r.getObject("user_id",UUID.class),r.getString("coin_id"),r.getString("direction"),r.getBigDecimal("target_price")));}
    public void cancel(UUID user,UUID id){if(jdbc.update("UPDATE price_alerts SET status='CANCELLED' WHERE id=? AND user_id=? AND status='OPEN'",id,user)==0)throw new ApiException(HttpStatus.CONFLICT,"No open alert found");}
    public static boolean matches(String direction,BigDecimal price,BigDecimal target){return "ABOVE".equals(direction)?price.compareTo(target)>=0:price.compareTo(target)<=0;}
    @Transactional public void trigger(Pending p,CoinPrice quote){if(matches(p.direction(),quote.price(),p.target())&&jdbc.update("UPDATE price_alerts SET status='TRIGGERED' WHERE id=? AND status='OPEN'",p.id())>0)notices.add(p.userId(),"PRICE_ALERT",p.coinId()+" reached "+quote.price()+" USD");}
}
