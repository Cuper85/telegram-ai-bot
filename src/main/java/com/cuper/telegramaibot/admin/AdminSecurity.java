package com.cuper.telegramaibot.admin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import com.cuper.telegramaibot.repository.TeamAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@Profile("admin")
public class AdminSecurity {
    static boolean validPassword(String value) {
        return value != null && !value.isBlank() && value.length() >= 14
                && value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
    }

    @Bean
    PasswordEncoder passwordEncoder() { return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }

    @Bean
    UserDetailsService accounts(@Value("${luna.password}") String password, PasswordEncoder encoder,
                                TeamAccountRepository accounts) {
        if (!validPassword(password))
            throw new IllegalStateException("Set LUNA_ADMIN_PASSWORD (at least 14 characters, up to 72 UTF-8 bytes)");
        String hash = encoder.encode(password);
        return login -> {
            if ("admin".equals(login)) return User.withUsername(login).password(hash).roles("OWNER").build();
            var row = accounts.findById(login).filter(a -> a.enabled)
                    .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
            return User.withUsername(row.login).password(row.passwordHash)
                    .authorities("ROLE_" + row.role, "SESSION_" + row.generation).build();
        };
    }

    // A disabled account or rotated password invalidates an already authenticated session.
    static class CurrentSession extends OncePerRequestFilter {
        private final TeamAccountRepository accounts;
        CurrentSession(TeamAccountRepository accounts) { this.accounts = accounts; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && !(auth instanceof AnonymousAuthenticationToken) && !"admin".equals(auth.getName())) {
                var row = accounts.findById(auth.getName()).orElse(null);
                if (row == null || !row.enabled || auth.getAuthorities().stream()
                        .noneMatch(a -> a.getAuthority().equals("SESSION_" + row.generation))) {
                    SecurityContextHolder.clearContext();
                    if (request.getSession(false) != null) request.getSession(false).invalidate();
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }
            }
            chain.doFilter(request, response);
        }
    }

    @Bean
    SecurityFilterChain ownerFilterChain(HttpSecurity http, TeamAccountRepository accounts) throws Exception {
        return http.addFilterBefore(new CurrentSession(accounts), AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a
                .requestMatchers("/signin.html", "/csrf", "/login.js", "/ui.css", "/mark.svg", "/ui.woff2").permitAll()
                .requestMatchers("/", "/index.html", "/app.js", "/crm.js", "/work.js", "/team.js",
                        "/api/state", "/api/attendance").hasAnyRole("OWNER","MANAGER","MASTER")
                .requestMatchers("/api/visits", "/api/clients", "/api/waitlist", "/api/reviews",
                        "/api/payments").hasAnyRole("OWNER","MANAGER")
                .anyRequest().hasRole("OWNER"))
                .formLogin(f -> f.loginPage("/signin.html").loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", true).failureUrl("/signin.html?error").permitAll())
                .exceptionHandling(e -> e.authenticationEntryPoint((request, response, error) -> {
                    if (PathPatternRequestMatcher.withDefaults().matcher("/api/**").matches(request))
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED).commence(request, response, error);
                    else new LoginUrlAuthenticationEntryPoint("/signin.html").commence(request, response, error);
                }))
                .logout(l -> l.logoutSuccessUrl("/signin.html").deleteCookies("JSESSIONID"))
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(
                        "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; object-src 'none'; base-uri 'none'; form-action 'self'")))
                .build();
    }
}
