package com.nexavory.transaction;
import jakarta.persistence.*;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
import com.nexavory.wallet.Currency;
@Entity @Table(name="wallet_transactions")
public class WalletTransaction {
 @Id private UUID id;
 private UUID senderId;
 @Column(nullable=false) private UUID recipientId;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal amount;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=3) private Currency currency;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=16) private Kind kind;
 @Column(nullable=false) private Instant createdAt;
 public enum Kind { DEPOSIT,TRANSFER }
 protected WalletTransaction(){}
 public WalletTransaction(UUID sender,UUID recipient,BigDecimal amount,Currency currency,Kind kind){id=UUID.randomUUID();senderId=sender;recipientId=recipient;this.amount=amount;this.currency=currency;this.kind=kind;createdAt=Instant.now();}
 public UUID getId(){return id;} public UUID getSenderId(){return senderId;} public UUID getRecipientId(){return recipientId;} public BigDecimal getAmount(){return amount;} public Currency getCurrency(){return currency;} public Kind getKind(){return kind;} public Instant getCreatedAt(){return createdAt;}
}
