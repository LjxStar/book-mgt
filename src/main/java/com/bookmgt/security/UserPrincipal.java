package com.bookmgt.security;

import com.bookmgt.common.enums.RoleName;
import com.bookmgt.entity.User;
import java.io.Serial;
import java.util.List;

import lombok.Getter;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class UserPrincipal implements UserDetails, CredentialsContainer {
    @Serial
    private static final long serialVersionUID = 1L;

    @Getter
    private final long id;
    private final String username;
    private final boolean enabled;
    private final List<SimpleGrantedAuthority> authorities;
    private String password;

    public UserPrincipal(User user, List<RoleName> roles) {
        id = user.getId();
        username = user.getUsername();
        enabled = Boolean.TRUE.equals(user.getEnabled());
        password = user.getPassword();
        authorities = roles.stream().map(RoleName::name).map(SimpleGrantedAuthority::new).toList();
    }

    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return password; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public List<SimpleGrantedAuthority> getAuthorities() { return authorities; }

    @Override
    public void eraseCredentials() {
        password = null;
    }
}
