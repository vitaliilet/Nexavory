package com.nexavory.exchange;

import com.nexavory.common.ApiException;
import com.nexavory.wallet.*;
import com.nexavory.automation.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDate;
import java.time.Instant;
import java.sql.Timestamp;

@Service
public class ExchangeService {
    private final WalletRepository wallets; private final JdbcTemplate jdbc; private final NotificationService notices;
    public ExchangeService(WalletRepository wallets,JdbcTemplate jdbc,NotificationService notices){this.wallets=wallets;this.jdbc=jdbc;this.notices=notices;}
    public record Exchange(UUID id,UUID fromWalletId,UUID toWalletId,String fromCurrency,String toCurrency,BigDecimal amount,BigDecimal received,BigDecimal rate,LocalDate rateDate,Instant createdAt){}
    public static BigDecimal received(BigDecimal amount,BigDecimal rate){return amount.multiply(rate).setScale(2,RoundingMode.DOWN);}
    @Transactional
    public Exchange execute(UUID user,UUID from,UUID to,BigDecimal amount,RateService.Rates rates){
        Money.validate(amount);
        if(from.equals(to)) throw new ApiException(HttpStatus.BAD_REQUEST,"Choose different wallets");
        UUID first=from.compareTo(to)<0?from:to, second=first.equals(from)?to:from;
        Wallet a=owned(user,first),b=owned(user,second),sender=first.equals(from)?a:b,recipient=first.equals(from)?b:a;
        var rate=RateService.cross(rates,sender.getCurrency(),recipient.getCurrency()); var result=received(amount,rate); Money.validate(result);
        sender.debit(amount);recipient.credit(result);
        var e=new Exchange(UUID.randomUUID(),from,to,sender.getCurrency().name(),recipient.getCurrency().name(),amount,result,rate,rates.date(),Instant.now());
        jdbc.update("INSERT INTO currency_exchanges VALUES (?,?,?,?,?,?,?,?,?,?,?)",e.id(),user,from,to,e.fromCurrency(),e.toCurrency(),amount,result,rate,java.sql.Date.valueOf(e.rateDate()),Timestamp.from(e.createdAt()));
        notices.add(user,"EXCHANGE","Exchanged "+amount+" "+e.fromCurrency()+" to "+result+" "+e.toCurrency()); return e;
    }
    private Wallet owned(UUID user,UUID id){return wallets.lock(id).filter(w->w.getUserId().equals(user)).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Wallet not found"));}
    public List<Exchange> history(UUID user){return jdbc.query("SELECT id,from_wallet,to_wallet,from_currency,to_currency,amount,received,rate,rate_date,created_at FROM currency_exchanges WHERE user_id=? ORDER BY created_at DESC LIMIT 100",(r,i)->new Exchange(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getBigDecimal(6),r.getBigDecimal(7),r.getBigDecimal(8),r.getDate(9).toLocalDate(),r.getTimestamp(10).toInstant()),user);}
}
