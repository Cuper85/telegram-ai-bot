package com.cuper.telegramaibot.admin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@Profile("admin")
public class AdminSecurity {
    @Bean
    InMemoryUserDetailsManager admin(@Value("${luna.password}") String password) {
        if (password.isBlank() || password.length() < 14 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new IllegalStateException("Set LUNA_ADMIN_PASSWORD (at least 14 characters, up to 72 UTF-8 bytes)");
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return new InMemoryUserDetailsManager(User.withUsername("admin")
                .password(encoder.encode(password)).roles("OWNER").build());
    }

    @Bean
    SecurityFilterChain ownerFilterChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a
                .requestMatchers("/signin.html", "/csrf", "/login.js", "/ui.css", "/mark.svg", "/ui.woff2").permitAll()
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
