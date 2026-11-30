package com.example.backend.controller;

import com.example.backend.dto.AuthResponseDto;
import com.example.backend.dto.LoginRequestDto;
import com.example.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String COOKIE_SESSION = "__Secure-sillage-refresh";
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@Valid @RequestBody LoginRequestDto request,
                                                @CookieValue(name = COOKIE_SESSION, required = false) String ancienJeton) {
        AuthService.Connexion connexion = authService.connecter(request, ancienJeton);
        ResponseEntity.BodyBuilder reponse = ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if (!connexion.duree().isZero() || ancienJeton != null) {
            reponse.header(HttpHeaders.SET_COOKIE, cookie(connexion.jeton(), connexion.duree()));
        }
        return reponse.body(connexion.session());
    }

    // Exiger du JSON empêche un formulaire HTML externe d'appeler ces routes à cookie.
    @PostMapping(path = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthResponseDto> refresh(@CookieValue(name = COOKIE_SESSION, required = false) String jeton) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authService.renouveler(jeton));
    }

    @PostMapping(path = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> logout(@CookieValue(name = COOKIE_SESSION, required = false) String jeton) {
        authService.deconnecter(jeton);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    private String cookie(String valeur, Duration duree) {
        return ResponseCookie.from(COOKIE_SESSION, valeur)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(duree)
                .build()
                .toString();
    }
}
