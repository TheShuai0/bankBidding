package com.bankBidding.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.SysUser;
import com.bankBidding.module.system.mapper.OrgMapper;
import com.bankBidding.module.system.mapper.SysUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final SysUserMapper userMapper;
    private final OrgMapper orgMapper;
    private final JwtUtil jwtUtil;

    public AuthService(SysUserMapper userMapper, OrgMapper orgMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.orgMapper = orgMapper;
        this.jwtUtil = jwtUtil;
    }

    /** 账号 + 口令登录。口令错误与账号不存在返回同一提示，避免账号枚举。 */
    public LoginVO login(String username, String password) {
        String account = username == null ? "" : username.trim();
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, account).last("limit 1"));
        if (user == null || !PasswordHasher.matches(password, user.getPasswordHash())) {
            throw ErrorCode.UNAUTHORIZED.ex("账号或密码不正确");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw ErrorCode.USER_DISABLED.ex();
        }

        CurrentUser cu = toCurrentUser(user);
        String token = jwtUtil.issue(cu);
        log.info("login ok user={} role={}", cu.userId(), cu.role());
        return new LoginVO(token, jwtUtil.ttlSeconds(), toUserInfo(cu),
                LoginVO.permissionsOf(cu.role()));
    }

    public LoginVO.UserInfo profile(CurrentUser cu) {
        CurrentUser fresh = reload(cu.userId());
        return toUserInfo(fresh);
    }

    /** 修改密码：先校验原密码，再校验新密码强度，最后写入新哈希。 */
    public void changePassword(CurrentUser cu, String oldPassword, String newPassword) {
        SysUser user = userMapper.selectById(cu.userId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.message());
        }
        if (!PasswordHasher.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCode.PARAM_INVALID.code(), "原密码不正确");
        }
        String next = newPassword == null ? "" : newPassword.trim();
        if (next.length() < 6 || next.length() > 32) {
            throw new BizException(ErrorCode.PARAM_INVALID.code(), "新密码长度需为 6–32 位");
        }
        if (PasswordHasher.matches(next, user.getPasswordHash())) {
            throw new BizException(ErrorCode.PARAM_INVALID.code(), "新密码不能与原密码相同");
        }
        user.setPasswordHash(PasswordHasher.hash(next));
        userMapper.updateById(user);
        log.info("password changed user={}", cu.userId());
    }

    public CurrentUser reload(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.message());
        }
        return toCurrentUser(user);
    }

    private CurrentUser toCurrentUser(SysUser user) {
        String orgName = null;
        if (user.getOrgId() != null) {
            Org org = orgMapper.selectById(user.getOrgId());
            orgName = org == null ? null : org.getName();
        }
        return new CurrentUser(user.getId(), user.getName(), user.getWecomUserid(),
                user.getOrgId(), orgName, user.getRole(), user.getJobTitle());
    }

    private LoginVO.UserInfo toUserInfo(CurrentUser cu) {
        return new LoginVO.UserInfo(cu.userId(), cu.name(), cu.wecomUserid(), cu.orgId(), cu.orgName(),
                cu.role(), LoginVO.roleNameOf(cu.role()), cu.jobTitle(), null);
    }
}