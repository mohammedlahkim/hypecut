package com.hypecut.account;

import com.hypecut.shared.error.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign up, log in, log out, "who am I".
 * The session lives in an HttpOnly cookie the page's JavaScript cannot read; changes also need the CSRF token
 * (the XSRF-TOKEN cookie, sent back by Angular as the X-XSRF-TOKEN header).
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AccountService accounts;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contextRepository;
    private final LoginAttempts attempts;

    AuthController(AccountService accounts, AuthenticationManager authenticationManager,
                   SecurityContextRepository contextRepository, LoginAttempts attempts) {
        this.accounts = accounts;
        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.attempts = attempts;
    }

    @PostMapping("/signup")
    ResponseEntity<MeResponse> signup(@Valid @RequestBody CredentialsRequest request,
                                      HttpServletRequest http, HttpServletResponse response) {
        AccountPrincipal principal = accounts.signup(request.email(), request.password());
        startSession(principal, http, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(accounts.me(principal.id()));
    }

    @PostMapping("/login")
    MeResponse login(@Valid @RequestBody CredentialsRequest request, HttpServletRequest http, HttpServletResponse response) {
        String email = UserAccount.normalize(request.email());
        if (attempts.blocked(email)) {
            throw new TooManyRequestsException("Too many wrong passwords. Wait a few minutes and try again.");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        } catch (AuthenticationException e) {
            attempts.failed(email);
            throw e; // → 401 from the security entry point
        }
        attempts.succeeded(email);
        AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
        startSession(principal, http, response);
        return accounts.me(principal.id());
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(HttpServletRequest http, HttpServletResponse response, Authentication authentication) {
        new SecurityContextLogoutHandler().logout(http, response, authentication);
        return ResponseEntity.noContent().build();
    }

    /** Also hands out the CSRF cookie: the page calls this first, so its next change carries the token. */
    @GetMapping("/me")
    MeResponse me(@AuthenticationPrincipal AccountPrincipal me, CsrfToken csrf) {
        csrf.getToken();
        return accounts.me(me.id());
    }

    /** Same answer for an unknown email and a wrong password: it must not reveal which accounts exist. */
    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail wrongCredentials() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Wrong email or password");
    }

    private void startSession(AccountPrincipal principal, HttpServletRequest http, HttpServletResponse response) {
        if (http.getSession(false) != null) {
            http.changeSessionId(); // a session id known before login must not stay valid after it (session fixation)
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, http, response);
    }
}
