package com.nexavory.automation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service){this.service=service;}
    @GetMapping public List<NotificationService.Notice> list(@AuthenticationPrincipal Jwt jwt){return service.list(UUID.fromString(jwt.getSubject()));}
    @PostMapping("/{id}/read") public void read(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){service.read(UUID.fromString(jwt.getSubject()),id);}
}
