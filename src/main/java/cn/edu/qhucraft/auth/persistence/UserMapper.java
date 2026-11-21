package cn.edu.qhucraft.auth.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.springframework.context.annotation.Profile;

@Mapper
@Profile("mysql")
public interface UserMapper {

    @Select("SELECT id, username, password_hash, display_name, role, assigned_pickup_point_id, status "
            + "FROM app_user WHERE username = #{username}")
    @Results(id = "userRowMap", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "username", property = "username"),
            @Result(column = "password_hash", property = "passwordHash"),
            @Result(column = "display_name", property = "displayName"),
            @Result(column = "role", property = "role"),
            @Result(column = "assigned_pickup_point_id", property = "assignedPickupPointId"),
            @Result(column = "status", property = "status")
    })
    UserRow findByUsername(@Param("username") String username);

    @Select("SELECT id, username, password_hash, display_name, role, assigned_pickup_point_id, status "
            + "FROM app_user WHERE id = #{id}")
    @Results(id = "userRowMapById", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "username", property = "username"),
            @Result(column = "password_hash", property = "passwordHash"),
            @Result(column = "display_name", property = "displayName"),
            @Result(column = "role", property = "role"),
            @Result(column = "assigned_pickup_point_id", property = "assignedPickupPointId"),
            @Result(column = "status", property = "status")
    })
    UserRow findById(@Param("id") long id);

    @Insert("INSERT INTO app_user (username, password_hash, display_name, role, assigned_pickup_point_id, status) "
            + "VALUES (#{username}, #{passwordHash}, #{displayName}, 'MEMBER', NULL, 'ACTIVE')")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(UserRow row);
}
