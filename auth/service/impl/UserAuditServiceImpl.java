package com.g01.ticket.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.auth.dto.AuditApproveDTO;
import com.g01.ticket.modules.auth.entity.SysUser;
import com.g01.ticket.modules.auth.entity.SysUserAuditLog;
import com.g01.ticket.modules.auth.mapper.SysUserAuditLogMapper;
import com.g01.ticket.modules.auth.mapper.SysUserMapper;
import com.g01.ticket.modules.auth.service.UserAuditService;
import com.g01.ticket.modules.auth.vo.PendingUserVO;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.notify.service.NotificationService;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuditServiceImpl implements UserAuditService {

    private static final Set<String> LEVELS = Set.of("JUNIOR", "MIDDLE", "SENIOR", "EXPERT");

    private final SysUserMapper userMapper;
    private final SysUserAuditLogMapper auditLogMapper;
    private final EngineerMapper engineerMapper;
    private final NotificationService notificationService;

    @Override
    public List<PendingUserVO> pending() {
        return userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getStatus, 2)
                        .orderByDesc(SysUser::getCreateTime))
                .stream().map(this::toPending).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long userId, AuditApproveDTO dto, LoginUser operator) {
        SysUser user = requirePending(userId);
        user.setStatus(1);
        userMapper.updateById(user);
        if (RoleCode.ENGINEER.name().equals(user.getRoleCode())) {
            ensureEngineerProfile(user, dto);
        }
        writeLog(user, "APPROVE", dtoSummary(dto), operator);
        notificationService.notifyUser(userId, "AUDIT_RESULT", "注册审核已通过",
                "你的工程师账号已通过审核，现在可以登录并接单了", null);
        log.info("账号审核通过 userId={} username={} operator={}", userId, user.getUsername(), operator.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long userId, String reason, LoginUser operator) {
        SysUser user = requirePending(userId);
        user.setStatus(0);
        userMapper.updateById(user);
        writeLog(user, "REJECT", reason, operator);
        notificationService.notifyUser(userId, "AUDIT_RESULT", "注册审核未通过",
                "你的工程师注册申请未通过" + (reason == null || reason.isBlank() ? "" : "：" + reason), null);
        log.info("账号审核拒绝 userId={} username={} operator={}", userId, user.getUsername(), operator.getUsername());
    }

    @Override
    public List<SysUserAuditLog> logs() {
        return auditLogMapper.selectList(Wrappers.<SysUserAuditLog>lambdaQuery()
                .orderByDesc(SysUserAuditLog::getCreateTime)
                .last("LIMIT 100"));
    }

    private SysUser requirePending(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "账号不存在");
        }
        if (user.getStatus() == null || user.getStatus() != 2) {
            throw new BizException(ResultCode.BIZ_ERROR, "该账号不在待审核状态");
        }
        return user;
    }

    /** 审核通过时自动补建工程师档案，保证 AI 候选池与「我的能力档案」可用。 */
    private void ensureEngineerProfile(SysUser user, AuditApproveDTO dto) {
        Long exists = engineerMapper.selectCount(Wrappers.<Engineer>lambdaQuery()
                .eq(Engineer::getUserId, user.getId()));
        if (exists != null && exists > 0) {
            return;
        }
        Engineer e = new Engineer();
        e.setUserId(user.getId());
        e.setName(user.getRealName());
        e.setGroupName(dto != null && dto.getGroupName() != null && !dto.getGroupName().isBlank()
                ? dto.getGroupName().trim() : "待分配组");
        e.setSkills(dto != null && dto.getSkills() != null && !dto.getSkills().isBlank()
                ? dto.getSkills().trim() : "OTHER");
        e.setCapacity(5);
        e.setCurrentLoad(0);
        e.setOnDuty(1);
        e.setAvgScore(BigDecimal.ZERO);
        e.setExperienceYears(0);
        e.setSkillLevel(dto != null && LEVELS.contains(dto.getSkillLevel()) ? dto.getSkillLevel() : "JUNIOR");
        e.setEvaluation("新注册工程师，待能力评估");
        e.setAssessmentScore(new BigDecimal("3.00"));
        engineerMapper.insert(e);
    }

    private String dtoSummary(AuditApproveDTO dto) {
        if (dto == null) return null;
        StringBuilder sb = new StringBuilder();
        if (dto.getGroupName() != null && !dto.getGroupName().isBlank()) sb.append("班组 ").append(dto.getGroupName().trim());
        if (dto.getSkills() != null && !dto.getSkills().isBlank()) {
            if (sb.length() > 0) sb.append("；");
            sb.append("技能 ").append(dto.getSkills().trim());
        }
        return sb.length() == 0 ? null : sb.toString();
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

    private PendingUserVO toPending(SysUser user) {
        RoleCode role = RoleCode.of(user.getRoleCode());
        return PendingUserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .phone(user.getPhone())
                .dept(user.getDept())
                .roleCode(user.getRoleCode())
                .roleLabel(role == null ? user.getRoleCode() : role.getLabel())
                .status(2)
                .statusLabel("待审核")
                .createTime(user.getCreateTime())
                .build();
    }
}
