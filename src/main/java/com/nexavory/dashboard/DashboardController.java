package com.nexavory.dashboard;
import com.nexavory.wallet.WalletService;
import com.nexavory.trading.TradingService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequestMapping("/api/dashboard")
public class DashboardController {
    private final JdbcTemplate jdbc; private final WalletService wallets; private final TradingService trading;
    public DashboardController(JdbcTemplate jdbc,WalletService wallets,TradingService trading){this.jdbc=jdbc;this.wallets=wallets;this.trading=trading;}
    public record Flow(String currency,BigDecimal deposits,BigDecimal incoming,BigDecimal outgoing,BigDecimal cardSpending){}
    public record Spending(String currency,String category,BigDecimal amount){}
    public record Summary(List<WalletService.WalletView> wallets,List<TradingService.Position> cryptoPositions,long unreadNotifications,List<Flow> last30Days,List<Spending> spendingByCategory){}
    @GetMapping public Summary summary(@AuthenticationPrincipal Jwt jwt){
        UUID u=UUID.fromString(jwt.getSubject());
        var flows=jdbc.query("""
            SELECT w.currency,
              coalesce((SELECT sum(t.amount) FROM wallet_transactions t WHERE t.recipient_id=w.id AND t.kind='DEPOSIT' AND t.created_at>=now()-interval '30 days'),0),
              coalesce((SELECT sum(t.amount) FROM wallet_transactions t JOIN wallets s ON s.id=t.sender_id WHERE t.recipient_id=w.id AND t.kind='TRANSFER' AND s.user_id<>w.user_id AND t.created_at>=now()-interval '30 days'),0),
              coalesce((SELECT sum(t.amount) FROM wallet_transactions t JOIN wallets r ON r.id=t.recipient_id WHERE t.sender_id=w.id AND r.user_id<>w.user_id AND t.created_at>=now()-interval '30 days'),0),
              coalesce((SELECT sum(p.amount) FROM card_payments p JOIN virtual_cards c ON c.id=p.card_id WHERE c.wallet_id=w.id AND p.created_at>=now()-interval '30 days'),0)
            FROM wallets w WHERE w.user_id=? ORDER BY w.currency
            """,(r,i)->new Flow(r.getString(1),r.getBigDecimal(2),r.getBigDecimal(3),r.getBigDecimal(4),r.getBigDecimal(5)),u);
        var spending=jdbc.query("SELECT currency,category,sum(amount) FROM card_payments WHERE user_id=? AND created_at>=now()-interval '30 days' GROUP BY currency,category ORDER BY currency,sum(amount) DESC",(r,i)->new Spending(r.getString(1),r.getString(2),r.getBigDecimal(3)),u);
        long unread=jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id=? AND read_at IS NULL",Long.class,u);
        return new Summary(wallets.list(u),trading.positions(u),unread,flows,spending);
    }
}
