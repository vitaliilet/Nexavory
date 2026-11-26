package com.nexavory.wallet;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;
@Entity @Table(name="wallets")
public class Wallet {
 @Id private UUID id;
 @Column(nullable=false) private UUID userId;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=3) private Currency currency;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal balance;
 protected Wallet(){}
 public Wallet(UUID userId,Currency currency){this.id=UUID.randomUUID();this.userId=userId;this.currency=currency;this.balance=new BigDecimal("0.00");}
 public UUID getId(){return id;} public UUID getUserId(){return userId;} public Currency getCurrency(){return currency;} public BigDecimal getBalance(){return balance;}
 public void credit(BigDecimal amount){Money.validate(amount);balance=balance.add(amount);}
 public void debit(BigDecimal amount){Money.validate(amount);if(balance.compareTo(amount)<0)throw new com.nexavory.common.ApiException(org.springframework.http.HttpStatus.CONFLICT,"Insufficient funds");balance=balance.subtract(amount);}
}
