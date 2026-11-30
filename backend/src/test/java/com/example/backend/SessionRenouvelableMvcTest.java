package com.example.backend;

import com.example.backend.controller.AuthController;
import com.example.backend.entity.SessionRenouvelable;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.exception.GlobalExceptionHandler;
import com.example.backend.repository.SessionRenouvelableRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.JwtInterceptor;
import com.example.backend.security.JwtService;
import com.example.backend.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessionRenouvelableMvcTest {

    private static final String COOKIE = "__Secure-sillage-refresh";
    private static final String IDENTIFIANTS = "\"email\":\"lea@alumni.test\",\"motDePasse\":\"password\"";
    private final User membre = new User();
    private final Map<String, SessionRenouvelable> sessions = new HashMap<>();
    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        membre.setId(2);
        membre.setEmail("lea@alumni.test");
        membre.setMotDePasse("hash-test");
        UserRepository utilisateurs = mock(UserRepository.class);
        when(utilisateurs.findByEmail(membre.getEmail())).thenReturn(Optional.of(membre));
        PasswordEncoder encodeur = mock(PasswordEncoder.class);
        when(encodeur.matches("password", "hash-test")).thenReturn(true);

        SessionRenouvelableRepository depot = mock(SessionRenouvelableRepository.class);
        when(depot.save(any(SessionRenouvelable.class))).thenAnswer(invocation -> {
            SessionRenouvelable session = invocation.getArgument(0);
            sessions.put(session.getEmpreinte(), session);
            return session;
        });
        when(depot.findById(anyString())).thenAnswer(invocation -> Optional.ofNullable(sessions.get(invocation.getArgument(0))));
        doAnswer(invocation -> sessions.remove(invocation.getArgument(0))).when(depot).revoquer(anyString());

        JwtService jwt = new JwtService(Base64.getEncoder().encodeToString(new byte[32]), 120);
        AuthService auth = new AuthService(utilisateurs, depot, encodeur, jwt, 7);
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(auth))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new JwtInterceptor(jwt))
                .build();
    }

    @Test
    void renouvellePuisRevoqueLaSession() throws Exception {
        Cookie cookie = connexionPersistante();
        assertThat(sessions).hasSize(1).doesNotContainKey(cookie.getValue());
        LocalDateTime expiration = sessions.values().iterator().next().getExpireLe();

        mvc.perform(json("refresh", "{}").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.resterConnecte").value(true))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        assertThat(sessions.values().iterator().next().getExpireLe()).isEqualTo(expiration);

        mvc.perform(json("logout", "{}").cookie(cookie))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));
        mvc.perform(json("refresh", "{}").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void conserveLaConnexionSimpleEtRevoqueUnAncienCookie() throws Exception {
        mvc.perform(json("login", "{" + IDENTIFIANTS + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resterConnecte").value(false))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        assertThat(sessions).isEmpty();

        Cookie cookie = connexionPersistante();
        mvc.perform(json("login", "{" + IDENTIFIANTS + ",\"resterConnecte\":false}").cookie(cookie))
                .andExpect(status().isOk());
        mvc.perform(json("refresh", "{}").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void refuseUneSessionExpireeOuUnCompteDesactive() throws Exception {
        Cookie cookie = connexionPersistante();
        String empreinte = sessions.keySet().iterator().next();
        LocalDateTime maintenant = LocalDateTime.now(ZoneOffset.UTC);
        sessions.put(empreinte, new SessionRenouvelable(empreinte, membre, maintenant.plusMinutes(1)));
        mvc.perform(json("refresh", "{}").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expireDansMinutes").value(1));

        membre.setStatut(StatutUser.SUSPENDU);
        mvc.perform(json("refresh", "{}").cookie(cookie)).andExpect(status().isUnauthorized());
        membre.setStatut(StatutUser.ACTIF);

        sessions.put(empreinte, new SessionRenouvelable(empreinte, membre, maintenant.minusSeconds(1)));
        mvc.perform(json("refresh", "{}").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    private Cookie connexionPersistante() throws Exception {
        String cookie = mvc.perform(json("login", "{" + IDENTIFIANTS + ",\"resterConnecte\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resterConnecte").value(true))
                .andReturn().getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(cookie).startsWith(COOKIE + "=")
                .contains("Max-Age=604800", "HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth");
        return new Cookie(COOKIE, cookie.substring(COOKIE.length() + 1, cookie.indexOf(';')));
    }

    private MockHttpServletRequestBuilder json(String action, String contenu) {
        return post("/api/auth/" + action).contentType(MediaType.APPLICATION_JSON).content(contenu);
    }
}
