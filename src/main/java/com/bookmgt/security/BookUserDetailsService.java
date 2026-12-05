package com.bookmgt.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bookmgt.entity.User;
import com.bookmgt.mapper.AccessMapper;
import com.bookmgt.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookUserDetailsService implements UserDetailsService {
    private final UserMapper users;
    private final AccessMapper access;

    @Override
    public UserPrincipal loadUserByUsername(String username) {
        User user = users.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("用户名或密码错误");
        }
        return new UserPrincipal(user, access.roles(user.getId()));
    }

    public UserPrincipal findActiveUser(long id) {
        User user = users.selectById(id);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            return null;
        }
        UserPrincipal principal = new UserPrincipal(user, access.roles(user.getId()));
        principal.eraseCredentials();
        return principal;
    }
}
