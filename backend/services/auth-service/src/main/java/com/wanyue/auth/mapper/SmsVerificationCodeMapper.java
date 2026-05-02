package com.wanyue.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wanyue.auth.entity.SmsVerificationCodeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SmsVerificationCodeMapper extends BaseMapper<SmsVerificationCodeEntity> {
    @Select("""
            select * from sms_verification_code
            where mobile = #{mobile} and biz_type = #{bizType}
              and deleted = 0
            order by created_at desc
            limit 1
            """)
    SmsVerificationCodeEntity selectLatest(@Param("mobile") String mobile, @Param("bizType") String bizType);
}
