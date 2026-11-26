package com.nexavory.card;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequestMapping("/api/cards")
public class CardController {
    private final CardService service;
    public CardController(CardService service){this.service=service;}
    public record Create(@NotNull UUID walletId,@NotBlank @Size(max=60) String label,@NotNull @Positive BigDecimal dailyLimit){}
    public record Update(@NotNull Boolean frozen,@NotNull @Positive BigDecimal dailyLimit){}
    public record Pay(@NotNull UUID requestId,@NotBlank @Size(max=100) String merchant,@NotBlank @Size(max=30) String category,@NotNull @Positive BigDecimal amount){}
    private UUID user(Jwt jwt){return UUID.fromString(jwt.getSubject());}
    @GetMapping public List<CardService.Card> list(@AuthenticationPrincipal Jwt jwt){return service.list(user(jwt));}
    @PostMapping public CardService.Card create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Create r){return service.create(user(jwt),r.walletId(),r.label(),r.dailyLimit());}
    @PatchMapping("/{id}") public CardService.Card update(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody Update r){return service.update(user(jwt),id,r.frozen(),r.dailyLimit());}
    @PostMapping("/{id}/payments") public CardService.Payment pay(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody Pay r){return service.pay(user(jwt),id,r.requestId(),r.merchant(),r.category(),r.amount());}
    @GetMapping("/payments") public List<CardService.Payment> history(@AuthenticationPrincipal Jwt jwt){return service.history(user(jwt));}
}
