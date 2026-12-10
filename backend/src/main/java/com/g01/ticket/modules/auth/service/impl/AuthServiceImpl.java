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
        user.setRoleCode(RoleCode.REPORTER.name());
        user.setStatus(1);
        userMapper.insert(user);

        log.info("用户注册成功 username={}", dto.getUsername());
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            // 统一提示，避免暴露"用户名是否存在"
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(ResultCode.FORBIDDEN, "账号已被禁用，请联系管理员");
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
                .build();
    }
}
