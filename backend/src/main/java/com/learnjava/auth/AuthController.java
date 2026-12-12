package com.learnjava.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.Principal;
import java.util.Locale;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class AuthController {
    private final Accounts accounts;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authenticationManager;
    private final HttpSessionSecurityContextRepository sessions;
    private final HttpSessionCsrfTokenRepository csrfTokens;
    private final String inviteCode;

    AuthController(Accounts accounts, PasswordEncoder encoder, AuthenticationManager authenticationManager,
                   HttpSessionSecurityContextRepository sessions, HttpSessionCsrfTokenRepository csrfTokens,
                   @Value("${learning.invite-code}") String inviteCode) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
        this.csrfTokens = csrfTokens;
        this.inviteCode = inviteCode;
    }

    @GetMapping("/api/session")
    Session session(Principal principal, CsrfToken csrf, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return new Session(principal == null ? null : principal.getName(), csrf.getToken());
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void register(@RequestBody Credentials credentials, HttpServletRequest request, HttpServletResponse response) {
        if (inviteCode.isBlank() || credentials.inviteCode() == null || !MessageDigest.isEqual(
                inviteCode.getBytes(StandardCharsets.UTF_8), credentials.inviteCode().getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid invite code.");
        }
        var username = normalize(credentials.username());
        var password = credentials.password();
        if (!username.matches("[a-z0-9][a-z0-9_.-]{2,31}") || password == null ||
                password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Use a 3–32 character username and an 8-character or longer password (up to 72 bytes).");
        }
        if (!accounts.create(username, encoder.encode(password))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is already in use.");
        }
        authenticate(username, password, request, response);
    }

    @PostMapping("/api/auth/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@RequestBody Credentials credentials, HttpServletRequest request, HttpServletResponse response) {
        var password = credentials.password();
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }
        authenticate(normalize(credentials.username()), password, request, response);
    }

    private void authenticate(String username, String password, HttpServletRequest request, HttpServletResponse response) {
        Authentication authenticated;
        try {
            authenticated = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        } catch (AuthenticationException failure) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }

        request.getSession();
        request.changeSessionId();
        csrfTokens.saveToken(null, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authenticated);
        SecurityContextHolder.setContext(context);
        sessions.saveContext(context, request, response);
    }

    private String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    record Credentials(String username, String password, String inviteCode) {}
    record Session(String username, String csrfToken) {}
}
