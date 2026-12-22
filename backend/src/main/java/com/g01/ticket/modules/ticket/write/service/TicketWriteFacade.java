package com.g01.ticket.modules.ticket.write.service;

import com.g01.ticket.modules.ticket.write.core.TicketCommand;
import com.g01.ticket.modules.ticket.write.core.TicketOperation;
import com.g01.ticket.modules.ticket.write.core.TicketRole;
import com.g01.ticket.modules.ticket.write.core.TicketWriteResult;
import com.g01.ticket.modules.ticket.write.dto.EditTicketDTO;
import com.g01.ticket.security.RoleCode;

import java.util.List;

/** 写流程门面：Controller 只依赖此接口。 */
public interface TicketWriteFacade {

    /** 执行写操作。role 由 Controller 从 A 的登录上下文取，不信任前端传参。 */
    TicketWriteResult write(TicketCommand cmd, RoleCode role, Long operatorId);

    /** 提交工单 + 生成 AI 建议（同一事务）。 */
    TicketWriteResult submitAndSuggest(TicketCommand cmd, Long operatorId);

    /** 采纳 AI 建议：调 C 的 markAdopted + 本模块派单，同一事务。 */
    TicketWriteResult adopt(Long ticketId, Long engineerId, Long operatorId);

    /** 驳回 AI 建议：调 C 的 markRejected（原因必填）+ 状态回流，同一事务。 */
    TicketWriteResult reject(Long ticketId, String reason, Long operatorId);

    /** 验收通过 + 提交人评分（可选），评分写回工程师档案历史平均分，同一事务。 */
    TicketWriteResult verify(Long ticketId, String requestId, Integer score, RoleCode role, Long operatorId);

    /** 调度员编辑工单基础信息（标题/描述/地点/分类/优先级），写操作记录，不改变状态。 */
    void editBasicInfo(Long ticketId, EditTicketDTO dto, Long operatorId);

    /**
     * 接单超时自动改派：回收当前派单后立即派给新的工程师，两次流转在同一事务中完成。
     * 仅由后台定时任务调用，operatorId 为系统选用的启用状态调度员账号。
     */
    TicketWriteResult autoReassign(Long ticketId, Long engineerId, Long operatorId);

    /** 当前状态/角色下可执行的按钮。 */
    List<TicketOperation> availableOperations(Long ticketId, TicketRole role);
}
