package com.wanyue.common.db;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.entity.UserAuthBindEntity;
import com.wanyue.common.entity.UserEntity;
import com.wanyue.common.mapper.UserAuthBindMapper;
import com.wanyue.common.mapper.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class UserRepository {
    private final UserMapper userMapper;
    private final UserAuthBindMapper userAuthBindMapper;

    public UserRepository(UserMapper userMapper, UserAuthBindMapper userAuthBindMapper) {
        this.userMapper = userMapper;
        this.userAuthBindMapper = userAuthBindMapper;
    }

    public Optional<UserRecord> findById(long id) {
        return Optional.ofNullable(userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getId, id)
                .eq(UserEntity::getDeleted, false)
                .last("limit 1"))).map(this::toRecord);
    }

    public Optional<UserRecord> findByMobile(String mobile) {
        return Optional.ofNullable(userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getMobile, mobile)
                .eq(UserEntity::getDeleted, false)
                .last("limit 1"))).map(this::toRecord);
    }

    public Optional<UserRecord> findByWechatOpenId(String openId) {
        return Optional.ofNullable(userMapper.selectByWechatOpenId(openId)).map(this::toRecord);
    }

    public Optional<String> findWechatOpenIdByUserId(long userId) {
        return Optional.ofNullable(userMapper.selectWechatOpenIdByUserId(userId));
    }

    public UserRecord createMobileUser(String mobile, String passwordHash) {
        String nickname = "学员" + mobile.substring(Math.max(0, mobile.length() - 4));
        long id = insertUser(mobile, passwordHash, nickname, RoleConstants.STUDENT);
        return findById(id).orElseThrow();
    }

    public UserRecord createWechatUser(String openId, String unionId) {
        String suffix = Integer.toHexString(Math.abs(openId.hashCode()));
        long userId = insertUser(null, null, "微信用户" + suffix.substring(0, Math.min(4, suffix.length())), RoleConstants.STUDENT);
        try {
            UserAuthBindEntity bind = new UserAuthBindEntity();
            bind.setUserId(userId);
            bind.setAuthType("wechat");
            bind.setOpenId(openId);
            bind.setUnionId(unionId);
            bind.setCreatedAt(LocalDateTime.now());
            userAuthBindMapper.insert(bind);
            return findById(userId).orElseThrow();
        } catch (Exception ex) {
            if (isWechatBindDuplicate(ex)) {
                markUserDeleted(userId);
            }
            throw ex;
        }
    }

    public void updatePassword(long userId, String passwordHash) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setPasswordHash(passwordHash);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void updateLastLoginAt(long userId) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setLastLoginAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void updateProfile(
            long userId,
            String nickname,
            String avatar,
            int gender,
            String province,
            String city,
            String district,
            String addressDetail,
            LocalDate birthDate,
            String profileTags,
            String customTags,
            Boolean onboardingCompleted
    ) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setNickname(nickname);
        user.setAvatar(avatar);
        user.setGender(gender);
        user.setProvince(province);
        user.setCity(city);
        user.setDistrict(district);
        user.setAddressDetail(addressDetail);
        if (birthDate != null) {
            user.setBirthDate(birthDate);
        }
        user.setProfileTags(profileTags);
        user.setCustomTags(customTags);
        if (onboardingCompleted != null) {
            user.setOnboardingCompleted(onboardingCompleted);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void updateTeacherAuthStatus(long userId, int teacherAuthStatus) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setTeacherAuthStatus(teacherAuthStatus);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void updateRoleAndTeacherAuthStatus(long userId, String roleType, int teacherAuthStatus) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setRoleType(roleType);
        user.setTeacherAuthStatus(teacherAuthStatus);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public boolean decreaseAiAvatarCredit(long userId, int cost) {
        if (cost <= 0) {
            return true;
        }
        int affectedRows = userMapper.update(null, new LambdaUpdateWrapper<UserEntity>()
                .eq(UserEntity::getId, userId)
                .eq(UserEntity::getDeleted, false)
                .ge(UserEntity::getAiAvatarCredit, cost)
                .setSql("ai_avatar_credit = ai_avatar_credit - " + cost)
                .set(UserEntity::getUpdatedAt, LocalDateTime.now()));
        return affectedRows > 0;
    }

    private long insertUser(String mobile, String passwordHash, String nickname, String roleType) {
        UserEntity user = new UserEntity();
        user.setMobile(mobile);
        user.setPasswordHash(passwordHash);
        user.setNickname(nickname);
        user.setGender(0);
        user.setOnboardingCompleted(false);
        user.setRoleType(roleType);
        user.setStatus(1);
        user.setDeleted(false);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);
        if (user.getId() == null) {
            throw new IllegalStateException("Failed to create user");
        }
        return user.getId();
    }

    private void markUserDeleted(long userId) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setDeleted(true);
        user.setDeletedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    private boolean isWechatBindDuplicate(Exception ex) {
        if (ex instanceof DuplicateKeyException) {
            return true;
        }
        Throwable cursor = ex;
        while (cursor != null) {
            String message = cursor.getMessage();
            if (message != null) {
                String lower = message.toLowerCase();
                if (lower.contains("duplicate entry")
                        && (lower.contains("uk_user_auth_open")
                        || lower.contains("user_auth_bind")
                        || lower.contains("for key 'user_auth")
                        || lower.contains("for key \"user_auth"))) {
                    return true;
                }
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private UserRecord toRecord(UserEntity user) {
        return new UserRecord(
                user.getId(),
                user.getMobile(),
                user.getPasswordHash(),
                user.getNickname(),
                user.getAvatar(),
                user.getGender() == null ? 0 : user.getGender(),
                user.getProvince(),
                user.getCity(),
                user.getDistrict(),
                user.getAddressDetail(),
                user.getBirthDate(),
                user.getProfileTags(),
                user.getCustomTags(),
                Boolean.TRUE.equals(user.getOnboardingCompleted()),
                user.getAiAvatarCredit() == null ? 0 : user.getAiAvatarCredit(),
                user.getRoleType(),
                user.getTeacherAuthStatus() == null ? 0 : user.getTeacherAuthStatus(),
                user.getStatus() == null ? 0 : user.getStatus(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
