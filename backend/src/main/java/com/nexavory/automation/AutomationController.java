package com.nexavory.automation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequestMapping("/api")
public class AutomationController {
    private final OrderService orders;private final AlertService alerts;
    public AutomationController(OrderService orders,AlertService alerts){this.orders=orders;this.alerts=alerts;}
    public record OrderRequest(@NotNull UUID walletId,@NotBlank String coinId,@NotNull @Pattern(regexp="BUY|SELL") String side,@NotNull @Positive @Digits(integer=20,fraction=8) BigDecimal amount,@NotNull @Positive @Digits(integer=16,fraction=12) BigDecimal targetPrice){}
    public record AlertRequest(@NotBlank String coinId,@NotNull @Pattern(regexp="ABOVE|BELOW") String direction,@NotNull @Positive @Digits(integer=16,fraction=12) BigDecimal targetPrice){}
    private UUID user(Jwt jwt){return UUID.fromString(jwt.getSubject());}
    @PostMapping("/trading/orders") public OrderService.Order createOrder(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody OrderRequest r){return orders.create(user(jwt),r.walletId(),r.coinId(),r.side(),r.amount(),r.targetPrice());}
    @GetMapping("/trading/orders") public List<OrderService.Order> orders(@AuthenticationPrincipal Jwt jwt){return orders.list(user(jwt));}
    @DeleteMapping("/trading/orders/{id}") public void cancelOrder(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){orders.cancel(user(jwt),id);}
    @PostMapping("/alerts") public AlertService.Alert createAlert(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody AlertRequest r){return alerts.create(user(jwt),r.coinId(),r.direction(),r.targetPrice());}
    @GetMapping("/alerts") public List<AlertService.Alert> alerts(@AuthenticationPrincipal Jwt jwt){return alerts.list(user(jwt));}
    @DeleteMapping("/alerts/{id}") public void cancelAlert(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){alerts.cancel(user(jwt),id);}
}
