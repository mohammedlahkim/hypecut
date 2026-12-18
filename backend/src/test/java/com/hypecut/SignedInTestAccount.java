package com.hypecut;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.account.AccountService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * For API tests that are not about accounts: every MockMvc request is sent as one logged-in test account,
 * with a valid CSRF token, so those tests read like before accounts existed.
 */
@TestConfiguration(proxyBeanMethods = false)
public class SignedInTestAccount {

    public static final String EMAIL = "tester@hypeclutch.test";

    @Bean
    MockMvcBuilderCustomizer signedInTestAccount(AccountService accounts) {
        AccountPrincipal tester = findOrCreate(accounts);
        return builder -> builder.defaultRequest(get("/").with(user(tester)).with(csrf()));
    }

    public static AccountPrincipal findOrCreate(AccountService accounts) {
        try {
            return accounts.loadUserByUsername(EMAIL);
        } catch (UsernameNotFoundException e) {
            return accounts.signup(EMAIL, "test password 123");
        }
    }
}
