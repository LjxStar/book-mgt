package com.bookmgt.service;

import com.bookmgt.common.PageResult;
import com.bookmgt.entity.Menu;
import com.bookmgt.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/**
 * 用户业务：注册登录、个人资料、密码、后台用户管理。
 */
public interface UserService {

    User register(String username, String phone, String password, String confirmation);

    void authenticate(String username, String password, HttpServletRequest request, HttpServletResponse response);

    User find(long userId);

    void updateProfile(long userId, String phone, String email, MultipartFile avatar);

    void changePassword(long userId, String oldPassword, String password, String confirmation);

    PageResult<User> search(String keyword, long page);

    void setEnabled(long actorId, long targetId, boolean enabled);

    void setAdmin(long actorId, long targetId, boolean admin);

    void delete(long actorId, long targetId);

    long count();

    List<Menu> menus(long userId);

    boolean isAdmin(long userId);

    /**
     * 校验操作人是否为启用状态的管理员，供其他业务调用。
     */
    void requireAdministrator(long actorId);

    /**
     * 给被举报用户累加一次违规记录。
     */
    void incrementViolationCount(long actorId, long targetId);
}
