package com.bookmgt.mapper;

import com.bookmgt.common.enums.RoleName;
import com.bookmgt.entity.Menu;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface AccessMapper {
    @Select("""
        SELECT r.role_name
        FROM user_role ur
        JOIN role r ON r.id = ur.role_id AND r.deleted = 0
        WHERE ur.user_id = #{userId}
        ORDER BY r.role_name
        """)
    List<RoleName> roles(long userId);

    @Select("""
        <script>
        SELECT ur.user_id
        FROM user_role ur
        JOIN role r ON r.id = ur.role_id AND r.deleted = 0
        WHERE r.role_name = #{role} AND ur.user_id IN
        <foreach collection="userIds" item="id" open="(" separator="," close=")">
            #{id}
        </foreach>
        </script>
        """)
    List<Long> usersWithRole(@Param("userIds") List<Long> userIds, @Param("role") RoleName role);

    @Select("""
        SELECT DISTINCT m.*
        FROM user_role ur
        JOIN role r ON r.id = ur.role_id AND r.deleted = 0
        JOIN role_menu rm ON rm.role_id = r.id
        JOIN menu m ON m.id = rm.menu_id AND m.deleted = 0 AND m.visible = 1
        WHERE ur.user_id = #{userId}
        ORDER BY m.sort, m.id
        """)
    List<Menu> menus(long userId);

    @Insert("""
        INSERT INTO user_role (user_id, role_id)
        SELECT #{userId}, id FROM role WHERE role_name = #{role} AND deleted = 0
        """)
    int grantRole(@Param("userId") long userId, @Param("role") RoleName role);

    @Delete("""
        DELETE ur FROM user_role ur
        JOIN role r ON r.id = ur.role_id
        WHERE ur.user_id = #{userId} AND r.role_name = #{role}
        """)
    int revokeRole(@Param("userId") long userId, @Param("role") RoleName role);
}
