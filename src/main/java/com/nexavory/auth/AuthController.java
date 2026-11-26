package com.nexavory.auth;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final AuthService service;
 public AuthController(AuthService service){this.service=service;}
 public record Register(@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(min=8,max=72) String password){}
 public record Login(@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(max=72) String password){}
 public record Refresh(@NotBlank @Size(max=128) String refreshToken){}
 @PostMapping("/register") @Operation(security={}) public AuthService.Tokens register(@Valid @RequestBody Register r){return service.register(r.email(),r.password());}
 @PostMapping("/login") @Operation(security={}) public AuthService.Tokens login(@Valid @RequestBody Login r){return service.login(r.email(),r.password());}
 @PostMapping("/refresh") @Operation(security={}) public AuthService.Tokens refresh(@Valid @RequestBody Refresh r){return service.refresh(r.refreshToken());}
 @PostMapping("/logout") public void logout(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Refresh r){service.logout(UUID.fromString(jwt.getSubject()),r.refreshToken());}
}
