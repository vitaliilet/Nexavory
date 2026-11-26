package com.nexavory.payment;
import com.nexavory.common.ApiException;
import com.nexavory.wallet.*;
import com.nexavory.transaction.WalletTransaction;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
@Service
public class QrService {
    private final JdbcTemplate jdbc; private final WalletRepository wallets; private final WalletService transfers; private final jakarta.persistence.EntityManager em;
    public QrService(JdbcTemplate jdbc,WalletRepository wallets,WalletService transfers,jakarta.persistence.EntityManager em){this.jdbc=jdbc;this.wallets=wallets;this.transfers=transfers;this.em=em;}
    public record Request(UUID id,UUID walletId,BigDecimal amount,String currency,Instant expiresAt,UUID transactionId,String payload){}
    public record Receipt(UUID requestId,UUID transactionId){}
    private static final String SELECT="SELECT id,wallet_id,amount,currency,expires_at,transaction_id,paid_by FROM qr_requests WHERE id=?";
    private record Stored(Request request,UUID paidBy){}
    private Stored find(UUID id,boolean lock){return jdbc.query(SELECT+(lock?" FOR UPDATE":""),(r,i)->new Stored(new Request(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getBigDecimal(3),r.getString(4),r.getTimestamp(5).toInstant(),r.getObject(6,UUID.class),"nexavory:pay:"+r.getObject(1,UUID.class)),r.getObject(7,UUID.class)),id).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Payment request not found"));}
    @Transactional public Request create(UUID user,UUID walletId,BigDecimal amount){
        Money.validate(amount); var w=wallets.findById(walletId).filter(x->x.getUserId().equals(user)).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Wallet not found"));
        UUID id=UUID.randomUUID(); jdbc.update("INSERT INTO qr_requests(id,user_id,wallet_id,amount,currency,expires_at) VALUES (?,?,?,?,?,now()+interval '15 minutes')",id,user,walletId,amount,w.getCurrency().name()); return find(id,false).request();
    }
    public Request preview(UUID id){return find(id,false).request();}
    @Transactional public Receipt pay(UUID user,UUID id,UUID fromWallet){
        Stored s=find(id,true); Request r=s.request();
        if(r.transactionId()!=null){if(user.equals(s.paidBy()))return new Receipt(id,r.transactionId());throw new ApiException(HttpStatus.CONFLICT,"Request already paid");}
        if(!Instant.now().isBefore(r.expiresAt()))throw new ApiException(HttpStatus.CONFLICT,"Payment request expired");
        WalletTransaction tx=transfers.transfer(user,fromWallet,r.walletId(),r.amount());
        em.flush();
        jdbc.update("UPDATE qr_requests SET paid_by=?,transaction_id=? WHERE id=?",user,tx.getId(),id);return new Receipt(id,tx.getId());
    }
}
