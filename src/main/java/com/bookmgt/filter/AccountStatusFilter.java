package com.bookmgt.filter;

import com.bookmgt.security.BookUserDetailsService;
import com.bookmgt.security.UserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
public final class AccountStatusFilter extends OncePerRequestFilter {
    private final BookUserDetailsService users;
    private final SecurityContextRepository contexts;
    private final RememberMeServices rememberMe;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/images/")
            || path.startsWith("/vendor/") || path.startsWith("/uploads/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current != null && current.getPrincipal() instanceof UserPrincipal principal) {
            UserPrincipal refreshed = users.findActiveUser(principal.getId());
            if (refreshed == null) {
                new SecurityContextLogoutHandler().logout(request, response, current);
                rememberMe.loginFail(request, response);
                response.sendRedirect(request.getContextPath() + "/login?disabled");
                return;
            }
            if (!principal.getAuthorities().equals(refreshed.getAuthorities())) {
                var authentication = UsernamePasswordAuthenticationToken.authenticated(
                    refreshed, null, refreshed.getAuthorities());
                authentication.setDetails(current.getDetails());
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                contexts.saveContext(context, request, response);
            }
        }
        chain.doFilter(request, response);
    }
}
