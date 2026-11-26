package com.nexavory.wallet;

import com.nexavory.transaction.WalletTransaction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;

import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api")
public class WalletController {

 private final WalletService service;

 public WalletController(WalletService service) {
  this.service = service;
 }

 public record Create(
         @NotNull Currency currency
 ) {}

 public record Deposit(
         @NotNull UUID walletId,
         @NotNull @Positive @Digits(integer = 7, fraction = 2)
         BigDecimal amount,
         @NotNull UUID requestId
 ) {}

 public record Transfer(
         @NotNull UUID fromWalletId,
         @NotNull UUID toWalletId,
         @NotNull @Positive @Digits(integer = 7, fraction = 2)
         BigDecimal amount,
         @NotNull UUID requestId
 ) {}

 private UUID user(Jwt jwt) {
  return UUID.fromString(jwt.getSubject());
 }

 @GetMapping("/wallets")
 public List<WalletService.WalletView> list(
         @AuthenticationPrincipal Jwt jwt
 ) {
  return service.list(user(jwt));
 }

 @PostMapping("/wallets")
 public WalletService.WalletView create(
         @AuthenticationPrincipal Jwt jwt,
         @Valid @RequestBody Create r
 ) {
  return service.create(user(jwt), r.currency());
 }

 @PostMapping("/wallets/deposit")
 public WalletTransaction deposit(
         @AuthenticationPrincipal Jwt jwt,
         @Valid @RequestBody Deposit r
 ) {
  return service.deposit(
          user(jwt),
          r.walletId(),
          r.amount(),
          r.requestId()
  );
 }

 @PostMapping("/transfers")
 public WalletTransaction transfer(
         @AuthenticationPrincipal Jwt jwt,
         @Valid @RequestBody Transfer r
 ) {
  return service.transfer(
          user(jwt),
          r.fromWalletId(),
          r.toWalletId(),
          r.amount(),
          r.requestId()
  );
 }

 public record History(
         List<WalletTransaction> items,
         int page,
         int size,
         long total
 ) {}

 @GetMapping("/transactions")
 public History history(
         @AuthenticationPrincipal Jwt jwt,
         @RequestParam(defaultValue = "0") int page,
         @RequestParam(defaultValue = "20") int size
 ) {
  var result = service.history(user(jwt), page, size);

  return new History(
          result.getContent(),
          page,
          size,
          result.getTotalElements()
  );
 }
}