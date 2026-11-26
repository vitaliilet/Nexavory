package com.nexavory.automation;
import com.nexavory.common.ApiException;
import com.nexavory.market.*;
import com.nexavory.trading.TradingService;
import com.nexavory.wallet.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;
import java.time.Instant;
import java.sql.ResultSet;
import java.sql.SQLException;
@Service
public class OrderService {
    private final JdbcTemplate jdbc; private final WalletRepository wallets; private final TradingService trading; private final NotificationService notices;
    public OrderService(JdbcTemplate jdbc,WalletRepository wallets,TradingService trading,NotificationService notices){this.jdbc=jdbc;this.wallets=wallets;this.trading=trading;this.notices=notices;}
    public record Order(UUID id,UUID walletId,String coinId,String side,BigDecimal amount,BigDecimal targetPrice,String status,UUID tradeId,String reason,Instant createdAt){}
    public record Pending(UUID id,UUID userId,String coinId){}
    private Order map(ResultSet r,int i)throws SQLException{return new Order(r.getObject("id",UUID.class),r.getObject("wallet_id",UUID.class),r.getString("coin_id"),r.getString("side"),r.getBigDecimal("amount"),r.getBigDecimal("target_price"),r.getString("status"),r.getObject("trade_id",UUID.class),r.getString("reason"),r.getTimestamp("created_at").toInstant());}
    @Transactional public Order create(UUID user,UUID walletId,String coin,String side,BigDecimal amount,BigDecimal target){
        MarketService.validateCoin(coin);
        var wallet=wallets.findById(walletId).filter(w->w.getUserId().equals(user)).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Wallet not found"));
        if(wallet.getCurrency()!=com.nexavory.wallet.Currency.USD)throw new ApiException(HttpStatus.BAD_REQUEST,"USD wallet required");
        if("BUY".equals(side))Money.validate(amount);else if(!"SELL".equals(side)||amount==null||amount.signum()<=0||amount.scale()>8)throw new ApiException(HttpStatus.BAD_REQUEST,"Invalid order");
        UUID id=UUID.randomUUID();jdbc.update("INSERT INTO limit_orders(id,user_id,wallet_id,coin_id,side,amount,target_price,status) VALUES (?,?,?,?,?,?,?,'OPEN')",id,user,walletId,coin,side,amount,target);return jdbc.query("SELECT * FROM limit_orders WHERE id=?",this::map,id).getFirst();
    }
    public List<Order> list(UUID user){return jdbc.query("SELECT * FROM limit_orders WHERE user_id=? ORDER BY created_at DESC LIMIT 100",this::map,user);}
    public List<Pending> pending(){return jdbc.query("SELECT id,user_id,coin_id FROM limit_orders WHERE status='OPEN' ORDER BY created_at",(r,i)->new Pending(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3)));}
    @Transactional public void cancel(UUID user,UUID id){if(jdbc.update("UPDATE limit_orders SET status='CANCELLED' WHERE id=? AND user_id=? AND status='OPEN'",id,user)==0)throw new ApiException(HttpStatus.CONFLICT,"No open order found");}
    public static boolean matches(String side,BigDecimal price,BigDecimal target){return "BUY".equals(side)?price.compareTo(target)<=0:price.compareTo(target)>=0;}
    @Transactional public void fill(Pending p,CoinPrice quote){
        var order=jdbc.query("SELECT * FROM limit_orders WHERE id=? AND user_id=? AND status='OPEN' FOR UPDATE",this::map,p.id(),p.userId()).stream().findFirst().orElse(null);
        if(order==null||!matches(order.side(),quote.price(),order.targetPrice()))return;
        var amount=order.amount().setScale("BUY".equals(order.side())?2:8);
        var trade=trading.execute(p.userId(),order.walletId(),quote,order.side(),amount);
        jdbc.update("UPDATE limit_orders SET status='FILLED',trade_id=? WHERE id=?",trade.id(),p.id());
        notices.add(p.userId(),"ORDER_FILLED",order.side()+" order filled: "+order.coinId());
    }
    @Transactional public void reject(Pending p,String reason){if(jdbc.update("UPDATE limit_orders SET status='REJECTED',reason=? WHERE id=? AND status='OPEN'",reason,p.id())>0)notices.add(p.userId(),"ORDER_REJECTED",reason);}
}
