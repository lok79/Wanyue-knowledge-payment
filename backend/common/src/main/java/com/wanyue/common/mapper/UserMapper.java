package com.wanyue.common.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wanyue.common.entity.UserEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {
    @Select("""
            select u.* from users u
            join user_auth_bind b on b.user_id = u.id
            where b.auth_type = 'wechat' and b.open_id = #{openId}
              and b.deleted = 0
              and u.deleted = 0
            limit 1
            """)
    UserEntity selectByWechatOpenId(@Param("openId") String openId);

    @Select("""
            select b.open_id
            from user_auth_bind b
            where b.user_id = #{userId}
              and b.auth_type = 'wechat'
              and b.deleted = 0
            order by b.id desc
            limit 1
            """)
    String selectWechatOpenIdByUserId(@Param("userId") long userId);
}
