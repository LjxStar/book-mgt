package com.bookmgt.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bookmgt.common.BizException;
import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.RoleName;
import com.bookmgt.entity.Menu;
import com.bookmgt.entity.User;
import com.bookmgt.mapper.AccessMapper;
import com.bookmgt.mapper.UserMapper;
import com.bookmgt.service.BookService;
import com.bookmgt.service.BookWorkflowLock;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.service.FileStorageService;
import com.bookmgt.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private static final int PAGE_SIZE = 15;
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserMapper users;
    private final AccessMapper access;
    private final PasswordEncoder passwords;
    private final FileStorageService files;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContexts;
    private final CsrfTokenRepository csrfTokens;
    private final BookWorkflowLock workflow;
    private final BookService books;
    private final ExchangeService exchanges;

    @Transactional
    public User register(String username, String phone, String password, String confirmation) {
        username = clean(username);
        phone = validatePhone(phone);
        if (username.length() < 4 || username.length() > 20) {
            throw new BizException("用户名须为 4–20 个字符");
        }
        validatePassword(password, confirmation);
        checkPhoneAndUsername(phone, username, null);
        User user = new User();
        user.setUsername(username);
        user.setPhone(phone);
        user.setPassword(passwords.encode(password));
        user.setEnabled(true);
        user.setViolationCount(0);
        try {
            users.insert(user);
        } catch (DuplicateKeyException exception) {
            throw new BizException("用户名或手机号已被使用");
        }
        if (access.grantRole(user.getId(), RoleName.ROLE_USER) != 1) {
            throw new BizException("未初始化普通用户角色，请检查数据库脚本");
        }
        return user;
    }

    public void authenticate(String username, String password, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(username.strip(), password));
        new ChangeSessionIdAuthenticationStrategy().onAuthentication(authentication, request, response);
        new CsrfAuthenticationStrategy(csrfTokens).onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContexts.saveContext(context, request, response);
    }

    public User find(long userId) {
        return requireUser(users.selectById(userId));
    }

    @Transactional
    public void updateProfile(long userId, String phone, String email, MultipartFile avatar) {
        phone = validatePhone(phone);
        email = clean(email);
        if (!email.isEmpty() && (email.length() > 100 || !EMAIL.matcher(email).matches())) {
            throw new BizException("邮箱格式不正确");
        }
        User user = requireEnabled(users.lockById(userId));
        checkPhoneAndUsername(phone, null, userId);
        var update = Wrappers.<User>lambdaUpdate().eq(User::getId, userId)
            .set(User::getPhone, phone).set(User::getEmail, email.isEmpty() ? null : email)
            .set(User::getUpdateUser, userId);
        if (avatar != null && !avatar.isEmpty()) {
            String url = files.upload(avatar, "avatars");
            update.set(User::getAvatar, url);
            files.deleteAfterCommit(user.getAvatar());
        }
        try {
            users.update(null, update);
        } catch (DuplicateKeyException exception) {
            throw new BizException("手机号已被使用");
        }
    }

    @Transactional
    public void changePassword(long userId, String oldPassword, String password, String confirmation) {
        validatePassword(password, confirmation);
        User user = requireEnabled(users.lockById(userId));
        if (oldPassword == null || !passwords.matches(oldPassword, user.getPassword())) {
            throw new BizException("旧密码不正确");
        }
        users.update(null, Wrappers.<User>lambdaUpdate().eq(User::getId, userId)
            .set(User::getPassword, passwords.encode(password)).set(User::getUpdateUser, userId));
    }

    public PageResult<User> search(String keyword, long page) {
        String search = clean(keyword);
        var query = Wrappers.<User>lambdaQuery();
        if (!search.isEmpty()) {
            query.and(fields -> fields.like(User::getUsername, search).or().like(User::getPhone, search));
        }
        query.orderByDesc(User::getId);
        Page<User> result = users.selectPage(Page.of(Math.max(1, page), PAGE_SIZE), query);
        if (!result.getRecords().isEmpty()) {
            List<Long> ids = result.getRecords().stream().map(User::getId).toList();
            var adminIds = new HashSet<>(access.usersWithRole(ids, RoleName.ROLE_ADMIN));
            result.getRecords().forEach(user -> user.setAdmin(adminIds.contains(user.getId())));
        }
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Transactional
    public void setEnabled(long actorId, long targetId, boolean enabled) {
        workflow.lock();
        requireAdministrator(actorId);
        User target = find(targetId);
        if (!enabled) {
            ensureManageable(actorId, target, "封禁");
        }
        if (Boolean.valueOf(enabled).equals(target.getEnabled())) {
            return;
        }
        users.update(null, Wrappers.<User>lambdaUpdate().eq(User::getId, targetId)
            .set(User::getEnabled, enabled).set(User::getUpdateUser, actorId));
        if (!enabled) {
            clearPendingExchanges(actorId, targetId);
        }
    }

    @Transactional
    public void setAdmin(long actorId, long targetId, boolean admin) {
        workflow.lock();
        requireAdministrator(actorId);
        User target = find(targetId);
        if (!admin && isInitialAdmin(target)) {
            throw new BizException("初始管理员的管理员角色不能取消");
        }
        boolean currentlyAdmin = isAdmin(targetId);
        if (admin && !currentlyAdmin) {
            if (access.grantRole(targetId, RoleName.ROLE_ADMIN) != 1) {
                throw new BizException("未初始化管理员角色，请检查数据库脚本");
            }
        } else if (!admin && currentlyAdmin) {
            if (!access.roles(targetId).contains(RoleName.ROLE_USER)
                    && access.grantRole(targetId, RoleName.ROLE_USER) != 1) {
                throw new BizException("未初始化普通用户角色，请检查数据库脚本");
            }
            access.revokeRole(targetId, RoleName.ROLE_ADMIN);
        }
    }

    @Transactional
    public void delete(long actorId, long targetId) {
        workflow.lock();
        requireAdministrator(actorId);
        User target = find(targetId);
        ensureManageable(actorId, target, "删除");
        users.update(null, Wrappers.<User>lambdaUpdate().eq(User::getId, targetId)
            .set(User::getEnabled, false).set(User::getUpdateUser, actorId));
        clearPendingExchanges(actorId, targetId);
        users.deleteById(targetId);
    }

    public long count() {
        return users.selectCount(null);
    }

    public List<Menu> menus(long userId) {
        return access.menus(userId);
    }

    public boolean isAdmin(long userId) {
        return access.roles(userId).contains(RoleName.ROLE_ADMIN);
    }

    public void requireAdministrator(long actorId) {
        requireEnabled(users.selectById(actorId));
        if (!isAdmin(actorId)) {
            throw new BizException("需要管理员权限");
        }
    }

    public void incrementViolationCount(long actorId, long targetId) {
        int affected = users.update(null, Wrappers.<User>lambdaUpdate().eq(User::getId, targetId)
            .setSql("violation_count = violation_count + 1").set(User::getUpdateUser, actorId));
        if (affected == 0) {
            throw new BizException("被举报用户不存在");
        }
    }

    private void clearPendingExchanges(long actorId, long targetId) {
        exchanges.expirePendingForUser(targetId, actorId);
        books.offShelfAvailableByOwner(targetId, actorId);
    }

    private void checkPhoneAndUsername(String phone, String username, Long exceptId) {
        if (username != null && users.exists(Wrappers.<User>lambdaQuery().eq(User::getUsername, username))) {
            throw new BizException("用户名已被使用");
        }
        if (users.exists(Wrappers.<User>lambdaQuery().eq(User::getPhone, phone)
                .ne(exceptId != null, User::getId, exceptId))) {
            throw new BizException("手机号已被使用");
        }
    }

    private static void ensureManageable(long actorId, User target, String action) {
        if (actorId == target.getId()) {
            throw new BizException("不能" + action + "自己的账号");
        }
        if (isInitialAdmin(target)) {
            throw new BizException("不能" + action + "初始管理员");
        }
    }

    private static boolean isInitialAdmin(User user) {
        return "admin".equalsIgnoreCase(user.getUsername());
    }

    private static User requireUser(User user) {
        if (user == null) {
            throw new BizException("用户不存在");
        }
        return user;
    }

    private static User requireEnabled(User user) {
        requireUser(user);
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new BizException("账号已被封禁");
        }
        return user;
    }

    private static String validatePhone(String value) {
        String phone = clean(value);
        if (!PHONE.matcher(phone).matches()) {
            throw new BizException("请输入正确的 11 位手机号");
        }
        return phone;
    }

    private static void validatePassword(String password, String confirmation) {
        if (password == null || password.length() < 6 || password.length() > 20) {
            throw new BizException("密码须为 6–20 个字符");
        }
        if (!password.equals(confirmation)) {
            throw new BizException("两次输入的密码不一致");
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }
}
