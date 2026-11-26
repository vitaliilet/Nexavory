package com.nexavory.payment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.UUID;
@RestController @RequestMapping("/api/qr")
public class QrController {
    private final QrService service;
    public QrController(QrService service){this.service=service;}
    public record Create(@NotNull UUID walletId,@NotNull @Positive BigDecimal amount){}
    public record Pay(@NotNull UUID fromWalletId){}
    @PostMapping public QrService.Request create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Create r){return service.create(UUID.fromString(jwt.getSubject()),r.walletId(),r.amount());}
    @GetMapping("/{id}") public QrService.Request preview(@PathVariable UUID id){return service.preview(id);}
    @GetMapping(value="/{id}/image",produces="image/svg+xml") public String image(@PathVariable UUID id){return QrImage.svg(service.preview(id).payload());}
    @PostMapping("/{id}/pay") public QrService.Receipt pay(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody Pay r){return service.pay(UUID.fromString(jwt.getSubject()),id,r.fromWalletId());}
}
