package com.nexavory.trading;

import com.nexavory.common.ApiException;
import com.nexavory.market.*;
import com.nexavory.wallet.Wallet;
import com.nexavory.wallet.WalletRepository;
import com.nexavory.wallet.Money;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class TradingService {
    private final JdbcTemplate jdbc;
    private final WalletRepository wallets;
    private final com.nexavory.automation.NotificationService notices;
    public TradingService(JdbcTemplate jdbc, WalletRepository wallets, com.nexavory.automation.NotificationService notices) { this.jdbc = jdbc; this.wallets = wallets; this.notices = notices; }
    public record Position(String coinId, BigDecimal quantity, BigDecimal costBasis) {}
    public record Trade(UUID id, String coinId, String side, BigDecimal quantity, BigDecimal price,
                        BigDecimal usdAmount, BigDecimal realizedPnl, Instant createdAt) {}
    public record History(List<Trade> items, int page, int size) {}
    @Transactional
    public Trade execute(UUID user, UUID walletId, CoinPrice quote, String side, BigDecimal amount) {
        // Every crypto mutation locks the user's unique USD wallet first. Existing deposits and transfers use the same lock.
        Wallet wallet = wallets.lock(walletId).filter(w -> w.getUserId().equals(user))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Wallet not found"));
        if (wallet.getCurrency() != com.nexavory.wallet.Currency.USD) throw new ApiException(HttpStatus.BAD_REQUEST, "Trading requires a USD wallet");
        String coin = quote.id();
        MarketService.validateCoin(coin);
        BigDecimal price = quote.price().setScale(12, RoundingMode.HALF_UP);
        var position = jdbc.query("SELECT coin_id, quantity, cost_basis FROM crypto_positions WHERE user_id=? AND coin_id=?",
                (rs, i) -> new Position(rs.getString(1), rs.getBigDecimal(2), rs.getBigDecimal(3)), user, coin)
                .stream().findFirst().orElse(new Position(coin, BigDecimal.ZERO, BigDecimal.ZERO));
        BigDecimal qty, usd, nextQty, nextCost, realized = BigDecimal.ZERO;
        if ("BUY".equals(side)) {
            Money.validate(amount);
            usd = amount.setScale(2);
            qty = TradeMath.quantity(usd, price);
            wallet.debit(usd);
            nextQty = position.quantity().add(qty);
            nextCost = position.costBasis().add(usd);
        } else if ("SELL".equals(side)) {
            qty = amount;
            if (qty == null || qty.signum() <= 0 || qty.scale() > 8) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid quantity");
            if (position.quantity().compareTo(qty) < 0) throw new ApiException(HttpStatus.CONFLICT, "Insufficient crypto balance");
            usd = TradeMath.proceeds(qty, price);
            Money.validate(usd);
            var released = TradeMath.releasedCost(position.costBasis(), position.quantity(), qty);
            wallet.credit(usd);
            nextQty = position.quantity().subtract(qty);
            nextCost = position.costBasis().subtract(released);
            realized = usd.subtract(released);
        } else throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid trade side");
        jdbc.update("INSERT INTO crypto_positions(user_id,coin_id,quantity,cost_basis) VALUES (?,?,?,?) " +
                "ON CONFLICT(user_id,coin_id) DO UPDATE SET quantity=EXCLUDED.quantity,cost_basis=EXCLUDED.cost_basis", user, coin, nextQty, nextCost);
        var trade = new Trade(UUID.randomUUID(), coin, side, qty, price, usd, realized, Instant.now());
        jdbc.update("INSERT INTO crypto_trades(id,user_id,wallet_id,coin_id,side,quantity,price,usd_amount,realized_pnl,created_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
                trade.id(), user, walletId, coin, side, qty, price, usd, realized, Timestamp.from(trade.createdAt()));
        notices.add(user, "TRADE", side + " " + qty + " " + coin + " for " + usd + " USD");
        return trade;
    }
    @Transactional(readOnly=true)
    public List<Position> positions(UUID user) {
        return jdbc.query("SELECT coin_id,quantity,cost_basis FROM crypto_positions WHERE user_id=? AND quantity>0 ORDER BY coin_id",
                (rs,i)->new Position(rs.getString(1),rs.getBigDecimal(2),rs.getBigDecimal(3)),user);
    }
    @Transactional(readOnly=true)
    public History history(UUID user, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid pagination");
        var items = jdbc.query("SELECT id,coin_id,side,quantity,price,usd_amount,realized_pnl,created_at FROM crypto_trades WHERE user_id=? ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?",
                (rs,i)->new Trade(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant()), user,size,(long)page*size);
        return new History(items,page,size);
    }
}
