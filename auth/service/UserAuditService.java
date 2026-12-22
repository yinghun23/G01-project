package com.g01.ticket.modules.auth.service;

import com.g01.ticket.modules.auth.dto.AuditApproveDTO;
import com.g01.ticket.modules.auth.entity.SysUserAuditLog;
import com.g01.ticket.modules.auth.vo.PendingUserVO;
import com.g01.ticket.security.LoginUser;

import java.util.List;

/** 工程师注册审核：仅调度员可操作。 */
public interface UserAuditService {

    List<PendingUserVO> pending();

    void approve(Long userId, AuditApproveDTO dto, LoginUser operator);

    void reject(Long userId, String reason, LoginUser operator);

    List<SysUserAuditLog> logs();
}
