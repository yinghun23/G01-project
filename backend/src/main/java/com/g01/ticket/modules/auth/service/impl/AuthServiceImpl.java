package com.g01.ticket.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.config.JwtProperties;
import com.g01.ticket.modules.auth.dto.LoginDTO;
import com.g01.ticket.modules.auth.dto.RegisterDTO;
import com.g01.ticket.modules.auth.entity.SysUser;
import com.g01.ticket.modules.auth.mapper.SysUserMapper;
import com.g01.ticket.modules.auth.service.AuthService;
import com.g01.ticket.modules.auth.vo.LoginVO;
import com.g01.ticket.modules.auth.vo.UserInfoVO;
import com.g01.ticket.modules.notify.service.NotificationService;
import com.g01.ticket.security.JwtUtil;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认证服务实现。
 * 注意：日志中只记录用户名，绝不打密码与 Token。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;
    private final NotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterDTO dto) {
        Long exists = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "用户名已存在");
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setPhone(dto.getPhone());
        user.setDept(dto.getDept());
        String roleCode = dto.getRoleCode() == null || dto.getRoleCode().isBlank()
                ? RoleCode.REPORTER.name() : dto.getRoleCode();
        // 工程师注册需调度员审核，status=2 待审核；提交人注册直接启用；调度员不允许自助注册
        if (RoleCode.DISPATCHER.name().equals(roleCode)) {
            throw new BizException(ResultCode.PARAM_ERROR, "不允许自助注册调度员账号");
        }
        user.setRoleCode(roleCode);
        user.setStatus(RoleCode.ENGINEER.name().equals(roleCode) ? 2 : 1);
        userMapper.insert(user);

        if (user.getStatus() == 2) {
            notificationService.notifyDispatchers("PENDING_USER", "有待审核的工程师账号",
                    "工程师账号 " + dto.getUsername() + "（" + dto.getRealName() + "）已注册，请在「账号审核」中处理",
                    null);
        }
        log.info("用户注册成功 username={} role={} status={}", dto.getUsername(), roleCode, user.getStatus());
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            // 统一提示，避免暴露"用户名是否存在"
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 2) {
            throw new BizException(ResultCode.FORBIDDEN, "账号待审核，请等待调度员审核通过后再登录");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(ResultCode.FORBIDDEN, "账号已被禁用或审核未通过，请联系管理员");
        }

        RoleCode role = RoleCode.of(user.getRoleCode());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "账号角色配置异常");
        }

        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(role)
                .dept(user.getDept())
                .build();

        String token = jwtUtil.generate(loginUser);
        log.info("用户登录成功 username={} role={}", user.getUsername(), role);

        return LoginVO.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtProperties.getExpire() / 1000)
                .user(toUserInfo(user, role))
                .build();
    }

    @Override
    public UserInfoVO currentUser() {
        Long userId = UserContext.getUserId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户不存在或已被删除");
        }
        return toUserInfo(user, RoleCode.of(user.getRoleCode()));
    }

    @Override
    public void logout() {
        LoginUser current = UserContext.get();
        if (current != null) {
            log.info("用户登出 username={}", current.getUsername());
        }
    }

    private UserInfoVO toUserInfo(SysUser user, RoleCode role) {
        return UserInfoVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(role == null ? null : role.name())
                .roleLabel(role == null ? null : role.getLabel())
                .dept(user.getDept())
                .status(user.getStatus())
                .statusLabel(statusLabel(user.getStatus()))
                .build();
    }

    /** 1 启用 / 0 禁用 / 2 待审核 */
    private String statusLabel(Integer status) {
        if (status == null) return null;
        return switch (status) {
            case 1 -> "已启用";
            case 2 -> "待审核";
            default -> "已禁用";
        };
    }
}
