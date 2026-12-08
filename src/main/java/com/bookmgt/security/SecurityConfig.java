package com.bookmgt.security;

import com.bookmgt.common.enums.RoleName;
import com.bookmgt.filter.AccountStatusFilter;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.RememberMeAuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration
public class SecurityConfig {
    private final String rememberMeKey;

    public SecurityConfig(@Value("${bookmgt.security.remember-key:}") String configuredRememberMeKey) {
        rememberMeKey = configuredRememberMeKey.isBlank() ? UUID.randomUUID().toString() : configuredRememberMeKey;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(BookUserDetailsService users, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(users);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider, new RememberMeAuthenticationProvider(rememberMeKey));
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new DelegatingSecurityContextRepository(new RequestAttributeSecurityContextRepository(),
            new HttpSessionSecurityContextRepository());
    }

    @Bean
    CsrfTokenRepository csrfTokens() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    RememberMeServices rememberMeServices(BookUserDetailsService users) {
        return new TokenBasedRememberMeServices(rememberMeKey, users);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager,
            BookUserDetailsService users, SecurityContextRepository contexts, CsrfTokenRepository csrfTokens,
            RememberMeServices rememberMe) throws Exception {
        return http
            .authenticationManager(authenticationManager)
            .securityContext(security -> security.securityContextRepository(contexts))
            .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
            .authorizeHttpRequests(requests -> requests
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/books/{id}", "/login", "/register", "/error",
                    "/css/**", "/js/**", "/images/**", "/vendor/**", "/uploads/**").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/css/**", "/js/**", "/images/**", "/vendor/**", "/uploads/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/login", "/register").permitAll()
                .requestMatchers("/admin", "/admin/**").hasAuthority(RoleName.ROLE_ADMIN.name())
                .anyRequest().authenticated())
            .formLogin(form -> form.loginPage("/login")
                .defaultSuccessUrl("/", true)
                .failureHandler((request, response, exception) -> response.sendRedirect(request.getContextPath()
                    + (exception instanceof DisabledException ? "/login?disabled" : "/login?error")))
                .permitAll())
            .rememberMe(remember -> remember.key(rememberMeKey).rememberMeServices(rememberMe))
            .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/"))
            .exceptionHandling(exceptions -> exceptions.accessDeniedHandler((request, response, error) ->
                response.sendError(HttpServletResponse.SC_FORBIDDEN)))
            .addFilterAfter(new AccountStatusFilter(users, contexts, rememberMe), RememberMeAuthenticationFilter.class)
            .build();
    }
}
