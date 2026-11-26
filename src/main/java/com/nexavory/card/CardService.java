package com.nexavory.card;

import com.nexavory.common.ApiException;
import com.nexavory.wallet.*;
import com.nexavory.automation.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class CardService {
    private final JdbcTemplate jdbc;
    private final WalletRepository wallets;
    private final NotificationService notices;
    private final SecureRandom random = new SecureRandom();
    public CardService(JdbcTemplate jdbc, WalletRepository wallets, NotificationService notices) {
        this.jdbc=jdbc; this.wallets=wallets; this.notices=notices;
    }
    public record Card(UUID id, UUID walletId, String label, String lastFour, boolean frozen, BigDecimal dailyLimit, Instant createdAt) {}
    public record Payment(UUID id, UUID cardId, UUID requestId, String merchant, String category, String currency, BigDecimal amount, Instant createdAt) {}
    private static final String CARD="SELECT id,wallet_id,label,last_four,frozen,daily_limit,created_at FROM virtual_cards WHERE user_id=?";
    private static final String PAYMENT="SELECT id,card_id,request_id,merchant,category,currency,amount,created_at FROM card_payments WHERE user_id=?";
    private static Card card(java.sql.ResultSet r,int i) throws java.sql.SQLException {return new Card(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3),r.getString(4),r.getBoolean(5),r.getBigDecimal(6),r.getTimestamp(7).toInstant());}
    private static Payment payment(java.sql.ResultSet r,int i) throws java.sql.SQLException {return new Payment(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getString(6),r.getBigDecimal(7),r.getTimestamp(8).toInstant());}
    private Wallet owned(UUID user, UUID id){return wallets.lock(id).filter(w->w.getUserId().equals(user)).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Wallet not found"));}
    private Card locked(UUID user, UUID id){return jdbc.query(CARD+" AND id=? FOR UPDATE",CardService::card,user,id).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Card not found"));}
    @Transactional public Card create(UUID user, UUID walletId, String label, BigDecimal limit){
        Money.validate(limit); owned(user,walletId);
        UUID id=UUID.randomUUID(); String last=String.format(Locale.ROOT,"%04d",random.nextInt(10000));
        jdbc.update("INSERT INTO virtual_cards(id,user_id,wallet_id,label,last_four,daily_limit) VALUES (?,?,?,?,?,?)",id,user,walletId,label,last,limit);
        return locked(user,id);
    }
    public List<Card> list(UUID user){return jdbc.query(CARD+" ORDER BY created_at DESC",CardService::card,user);}
    @Transactional public Card update(UUID user, UUID id, boolean frozen, BigDecimal limit){
        Money.validate(limit); locked(user,id);
        jdbc.update("UPDATE virtual_cards SET frozen=?,daily_limit=? WHERE id=?",frozen,limit,id); return locked(user,id);
    }
    public static void checkLimit(BigDecimal spent,BigDecimal amount,BigDecimal limit){if(spent.add(amount).compareTo(limit)>0)throw new ApiException(HttpStatus.CONFLICT,"Daily card limit exceeded");}
    @Transactional public Payment pay(UUID user, UUID cardId, UUID requestId, String merchant, String category, BigDecimal amount){
        Money.validate(amount);
        // Serialize request IDs across all cards belonging to this user.
        jdbc.queryForObject("SELECT id FROM app_users WHERE id=? FOR NO KEY UPDATE",UUID.class,user);
        var previous=jdbc.query(PAYMENT+" AND request_id=?",CardService::payment,user,requestId).stream().findFirst();
        if(previous.isPresent()){
            Payment p=previous.get();
            if(!p.cardId().equals(cardId)||!p.merchant().equals(merchant)||!p.category().equals(category)||p.amount().compareTo(amount)!=0)throw new ApiException(HttpStatus.CONFLICT,"Request ID already used with different payment details");
            return p;
        }
        Card c=locked(user,cardId);
        if(c.frozen())throw new ApiException(HttpStatus.CONFLICT,"Card is frozen");
        Wallet w=owned(user,c.walletId());
        BigDecimal spent=jdbc.queryForObject("SELECT coalesce(sum(amount),0) FROM card_payments WHERE card_id=? AND created_at >= date_trunc('day',now() AT TIME ZONE 'UTC') AT TIME ZONE 'UTC'",BigDecimal.class,cardId);
        checkLimit(spent,amount,c.dailyLimit()); w.debit(amount);
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO card_payments(id,user_id,card_id,request_id,merchant,category,currency,amount) VALUES (?,?,?,?,?,?,?,?)",id,user,cardId,requestId,merchant,category,w.getCurrency().name(),amount);
        notices.add(user,"CARD_PAYMENT","Paid "+amount+" "+w.getCurrency()+" at "+merchant);
        return jdbc.query(PAYMENT+" AND id=?",CardService::payment,user,id).getFirst();
    }
    public List<Payment> history(UUID user){return jdbc.query(PAYMENT+" ORDER BY created_at DESC,id DESC LIMIT 100",CardService::payment,user);}
}
