package com.nexavory.wallet;

import com.nexavory.transaction.*;
import com.nexavory.common.ApiException;
import com.nexavory.automation.NotificationService;

import java.util.*;
import java.math.BigDecimal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;

@Service
public class WalletService {

 private final WalletRepository wallets;
 private final TransactionRepository transactions;
 private final NotificationService notices;
 private final WalletOperationRepository operations;

 public WalletService(
         WalletRepository wallets,
         TransactionRepository transactions,
         NotificationService notices,
         WalletOperationRepository operations
 ) {
  this.wallets = wallets;
  this.transactions = transactions;
  this.notices = notices;
  this.operations = operations;
 }

 public record WalletView(
         UUID id,
         Currency currency,
         BigDecimal balance
 ) {
  static WalletView of(Wallet w) {
   return new WalletView(
           w.getId(),
           w.getCurrency(),
           w.getBalance()
   );
  }
 }

 @Transactional
 public WalletView create(UUID user, Currency currency) {
  if (wallets.findByUserIdAndCurrency(user, currency).isPresent()) {
   throw new ApiException(
           HttpStatus.CONFLICT,
           "Wallet already exists"
   );
  }

  return WalletView.of(
          wallets.saveAndFlush(new Wallet(user, currency))
  );
 }

 @Transactional(readOnly = true)
 public List<WalletView> list(UUID user) {
  return wallets.findByUserId(user)
          .stream()
          .map(WalletView::of)
          .toList();
 }

 @Transactional
 public WalletTransaction deposit(
         UUID user,
         UUID id,
         BigDecimal amount
 ) {
  return deposit(user, id, amount, UUID.randomUUID());
 }

 @Transactional
 public WalletTransaction deposit(
         UUID user,
         UUID id,
         BigDecimal amount,
         UUID requestId
 ) {
  Money.validate(amount);

  if (!operations.reserve(
          user, requestId, "DEPOSIT",
          null, id, amount
  )) {
   return replay(
           user, requestId, "DEPOSIT",
           null, id, amount
   );
  }

  Wallet w = lock(id);
  own(user, w);

  w.credit(amount);

  notices.add(
          user,
          "DEPOSIT",
          "Deposited " + amount + " " + w.getCurrency()
  );

  WalletTransaction transaction =
          transactions.saveAndFlush(
                  new WalletTransaction(
                          null,
                          id,
                          amount,
                          w.getCurrency(),
                          WalletTransaction.Kind.DEPOSIT
                  )
          );

  operations.complete(
          user, requestId, transaction.getId()
  );

  return transaction;
 }

 @Transactional
 public WalletTransaction transfer(
         UUID user,
         UUID from,
         UUID to,
         BigDecimal amount
 ) {
  return transfer(
          user, from, to, amount, UUID.randomUUID()
  );
 }

 @Transactional
 public WalletTransaction transfer(
         UUID user,
         UUID from,
         UUID to,
         BigDecimal amount,
         UUID requestId
 ) {
  Money.validate(amount);

  if (from.equals(to)) {
   throw new ApiException(
           HttpStatus.BAD_REQUEST,
           "Cannot transfer to same wallet"
   );
  }

  if (!operations.reserve(
          user, requestId, "TRANSFER",
          from, to, amount
  )) {
   return replay(
           user, requestId, "TRANSFER",
           from, to, amount
   );
  }

  UUID first = from.compareTo(to) < 0 ? from : to;
  UUID second = first.equals(from) ? to : from;

  Wallet a = lock(first);
  Wallet b = lock(second);

  Wallet sender = first.equals(from) ? a : b;
  Wallet recipient = first.equals(from) ? b : a;

  own(user, sender);

  if (sender.getCurrency() != recipient.getCurrency()) {
   throw new ApiException(
           HttpStatus.BAD_REQUEST,
           "Currencies must match"
   );
  }

  sender.debit(amount);
  recipient.credit(amount);

  notices.add(
          user,
          "TRANSFER_SENT",
          "Sent " + amount + " " + sender.getCurrency()
  );

  notices.add(
          recipient.getUserId(),
          "TRANSFER_RECEIVED",
          "Received " + amount + " " + sender.getCurrency()
  );

  WalletTransaction transaction =
          transactions.saveAndFlush(
                  new WalletTransaction(
                          from,
                          to,
                          amount,
                          sender.getCurrency(),
                          WalletTransaction.Kind.TRANSFER
                  )
          );

  operations.complete(
          user, requestId, transaction.getId()
  );

  return transaction;
 }

 private WalletTransaction replay(
         UUID user,
         UUID requestId,
         String operation,
         UUID senderId,
         UUID recipientId,
         BigDecimal amount
 ) {
  var existing = operations.find(user, requestId)
          .orElseThrow(() -> new ApiException(
                  HttpStatus.CONFLICT,
                  "Operation not found"
          ));

  if (!existing.operation().equals(operation)
          || !Objects.equals(existing.senderId(), senderId)
          || !Objects.equals(existing.recipientId(), recipientId)
          || existing.amount().compareTo(amount) != 0) {

   throw new ApiException(
           HttpStatus.CONFLICT,
           "Request ID already used with different parameters"
   );
  }

  if (existing.transactionId() == null) {
   throw new ApiException(
           HttpStatus.CONFLICT,
           "Operation is not completed"
   );
  }

  return transactions.findById(existing.transactionId())
          .orElseThrow(() -> new ApiException(
                  HttpStatus.CONFLICT,
                  "Transaction not found"
          ));
 }

 @Transactional(readOnly = true)
 public Page<WalletTransaction> history(
         UUID user,
         int page,
         int size
 ) {
  if (page < 0 || size < 1 || size > 100) {
   throw new ApiException(
           HttpStatus.BAD_REQUEST,
           "Invalid pagination"
   );
  }

  return transactions.history(
          user,
          PageRequest.of(
                  page,
                  size,
                  Sort.by(
                          Sort.Direction.DESC,
                          "createdAt",
                          "id"
                  )
          )
  );
 }

 private Wallet lock(UUID id) {
  return wallets.lock(id)
          .orElseThrow(() -> new ApiException(
                  HttpStatus.NOT_FOUND,
                  "Wallet not found"
          ));
 }

 private void own(UUID user, Wallet w) {
  if (!w.getUserId().equals(user)) {
   throw new ApiException(
           HttpStatus.NOT_FOUND,
           "Wallet not found"
   );
  }
 }
}