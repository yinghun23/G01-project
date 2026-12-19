package com.g01.ticket.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.auth.dto.PasswordChangeDTO;
import com.g01.ticket.modules.auth.dto.UserManageDTO;
import com.g01.ticket.modules.auth.dto.UserQueryDTO;
import com.g01.ticket.modules.auth.entity.SysUser;
import com.g01.ticket.modules.auth.entity.SysUserAuditLog;
import com.g01.ticket.modules.auth.mapper.SysUserAuditLogMapper;
import com.g01.ticket.modules.auth.mapper.SysUserMapper;
import com.g01.ticket.modules.auth.service.UserManageService;
import com.g01.ticket.modules.auth.vo.UserManageVO;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.notify.service.NotificationService;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserManageServiceImpl implements UserManageService {

    private final SysUserMapper userMapper;
    private final SysUserAuditLogMapper auditLogMapper;
    private final EngineerMapper engineerMapper;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    @Override
    public PageResult<UserManageVO> list(UserQueryDTO query) {
        var wrapper = Wrappers.<SysUser>lambdaQuery();
        if (trim(query.getKeyword()) != null && !trim(query.getKeyword()).isEmpty()) {
            String kw = trim(query.getKeyword());
            wrapper.and(w -> w.like(SysUser::getUsername, kw).or().like(SysUser::getRealName, kw));
        }
        wrapper.eq(query.getStatus() != null, SysUser::getStatus, query.getStatus())
                .eq(query.getRoleCode() != null && !query.getRoleCode().isBlank(), SysUser::getRoleCode, query.getRoleCode())
                .orderByAsc(SysUser::getId);
        List<SysUser> all = userMapper.selectList(wrapper);
        long total = all.size();
        int from = (int) Math.min((query.getPageNum() - 1) * query.getPageSize(), total);
        int to = (int) Math.min(from + query.getPageSize(), total);
        List<UserManageVO> list = all.subList(from, to).stream().map(this::toVO).toList();
        return PageResult.of(total, query.getPageNum(), query.getPageSize(), list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void manage(Long userId, UserManageDTO dto, LoginUser operator) {
        SysUser user = require(userId);
        if (user.getId().equals(operator.getUserId())) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能对自己的账号做此操作，修改密码请使用「修改密码」");
        }
        if (user.getStatus() != null && user.getStatus() == 2) {
            throw new BizException(ResultCode.BIZ_ERROR, "待审核账号请在「账号审核」中处理");
        }
        List<String> changes = new ArrayList<>();
        SysUser update = new SysUser();
        update.setId(userId);

        if (dto.getStatus() != null) {
            if (dto.getStatus() != 0 && dto.getStatus() != 1) {
                throw new BizException(ResultCode.PARAM_ERROR, "状态只能是 0 禁用或 1 启用");
            }
            if (!dto.getStatus().equals(user.getStatus())) {
                if (dto.getStatus() == 0 && RoleCode.DISPATCHER.name().equals(user.getRoleCode())) {
                    long enabledDispatchers = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                            .eq(SysUser::getRoleCode, RoleCode.DISPATCHER.name())
                            .eq(SysUser::getStatus, 1));
                    if (enabledDispatchers <= 1) {
                        throw new BizException(ResultCode.BIZ_ERROR, "不能禁用最后一个启用中的调度员");
                    }
                }
                update.setStatus(dto.getStatus());
                changes.add(dto.getStatus() == 1 ? "ENABLE:启用账号" : "DISABLE:禁用账号");
            }
        }
        if (dto.getRoleCode() != null && !dto.getRoleCode().equals(user.getRoleCode())) {
            if (RoleCode.DISPATCHER.name().equals(user.getRoleCode())) {
                long enabledDispatchers = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getRoleCode, RoleCode.DISPATCHER.name())
                        .eq(SysUser::getStatus, 1));
                if (enabledDispatchers <= 1) {
                    throw new BizException(ResultCode.BIZ_ERROR, "不能改变最后一个启用中调度员的角色");
                }
            }
            update.setRoleCode(dto.getRoleCode());
            changes.add("ROLE_CHANGE:角色 " + user.getRoleCode() + " → " + dto.getRoleCode());
            if (RoleCode.ENGINEER.name().equals(dto.getRoleCode())) {
                ensureEngineerProfile(user);
            }
        }
        if (dto.getNewPassword() != null && !dto.getNewPassword().isBlank()) {
            update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
            changes.add("RESET_PASSWORD:重置密码");
        }
        if (changes.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "没有需要变更的内容");
        }
        userMapper.updateById(update);

        for (String change : changes) {
            String[] parts = change.split(":", 2);
            writeLog(user, parts[0], parts[1] + appendReason(dto.getReason()), operator);
        }
        notificationService.notifyUser(userId, "ACCOUNT_CHANGE", "账号信息已变更",
                "调度员 " + operator.getUsername() + " 更新了你的账号：" + String.join("；", changes.stream()
                        .map(c -> c.split(":", 2)[1]).toList()), null);
        log.info("账号管理 userId={} username={} operator={} changes={}",
                userId, user.getUsername(), operator.getUsername(), changes);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(PasswordChangeDTO dto, LoginUser operator) {
        SysUser user = require(operator.getUserId());
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BizException(ResultCode.PARAM_ERROR, "原密码不正确");
        }
        if (passwordEncoder.matches(dto.getNewPassword(), user.getPassword())) {
            throw new BizException(ResultCode.PARAM_ERROR, "新密码不能与原密码相同");
        }
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(update);
        writeLog(user, "CHANGE_PASSWORD", "本人修改密码", operator);
        log.info("用户修改密码成功 username={}", user.getUsername());
    }

    private SysUser require(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "账号不存在");
        }
        return user;
    }

    private void ensureEngineerProfile(SysUser user) {
        Long exists = engineerMapper.selectCount(Wrappers.<Engineer>lambdaQuery()
                .eq(Engineer::getUserId, user.getId()));
        if (exists != null && exists > 0) return;
        Engineer e = new Engineer();
        e.setUserId(user.getId());
        e.setName(user.getRealName());
        e.setGroupName("待分配组");
        e.setSkills("OTHER");
        e.setCapacity(5);
        e.setCurrentLoad(0);
        e.setOnDuty(1);
        e.setAvgScore(BigDecimal.ZERO);
        e.setExperienceYears(0);
        e.setSkillLevel("JUNIOR");
        e.setEvaluation("由账号管理调整角色后建档，待能力评估");
        e.setAssessmentScore(new BigDecimal("3.00"));
        engineerMapper.insert(e);
    }

    private String appendReason(String reason) {
        return reason == null || reason.isBlank() ? "" : "（备注：" + reason.trim() + "）";
    }

    private void writeLog(SysUser user, String action, String reason, LoginUser operator) {
        SysUserAuditLog log = new SysUserAuditLog();
        log.setUserId(user.getId());
        log.setUsername(user.getUsername());
        log.setOperatorId(operator.getUserId());
        log.setOperatorName(operator.getRealName() == null || operator.getRealName().isBlank()
                ? operator.getUsername() : operator.getRealName());
        log.setAction(action);
        log.setReason(reason);
        auditLogMapper.insert(log);
    }

    private UserManageVO toVO(SysUser user) {
        RoleCode role = RoleCode.of(user.getRoleCode());
        Long profileCount = engineerMapper.selectCount(Wrappers.<Engineer>lambdaQuery()
                .eq(Engineer::getUserId, user.getId()));
        return UserManageVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .phone(user.getPhone())
                .dept(user.getDept())
                .roleCode(user.getRoleCode())
                .roleLabel(role == null ? user.getRoleCode() : role.getLabel())
                .status(user.getStatus())
                .statusLabel(statusLabel(user.getStatus()))
                .hasEngineerProfile(profileCount != null && profileCount > 0)
                .createTime(user.getCreateTime())
                .updateTime(user.getUpdateTime())
                .build();
    }

    private String statusLabel(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 1 -> "已启用";
            case 2 -> "待审核";
            default -> "已禁用";
        };
    }

    private String trim(String s) {
        return s == null ? null : s.trim();
    }
}
