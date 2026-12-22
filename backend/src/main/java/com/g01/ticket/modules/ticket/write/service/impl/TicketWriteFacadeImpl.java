package com.g01.ticket.modules.ticket.write.service.impl;

import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.ai.entity.AiSuggestion;
import com.g01.ticket.modules.ai.service.SuggestionService;
import com.g01.ticket.modules.notify.service.NotificationService;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.write.core.*;
import com.g01.ticket.modules.ticket.write.dto.EditTicketDTO;
import com.g01.ticket.modules.ticket.write.service.TicketWriteFacade;
import com.g01.ticket.security.RoleCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 写流程门面实现：@Transactional 划事务边界，把核心写流程与 C 的建议引擎串起来。
 * 任何一步失败（状态校验、乐观锁、C 写建议失败）整体回滚。
 */
@Service
@RequiredArgsConstructor
public class TicketWriteFacadeImpl implements TicketWriteFacade {

    private final TicketWriteService writeService;
    private final MyBatisTicketWriteStore store;
    private final SuggestionService suggestionService;
    private final NotificationService notificationService;
    private final TicketRatingService ratingService;
    private final TicketEditService ticketEditService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketWriteResult write(TicketCommand cmd, RoleCode role, Long operatorId) {
        cmd.role(mapRole(role)).operator(operatorId);
        TicketRow before = cmd.getTicketId() == null ? null : store.findById(cmd.getTicketId());
        TicketWriteResult result = translate(() -> writeService.execute(cmd));
        Long ticketId = cmd.getTicketId() != null ? cmd.getTicketId() : result.getTicketId();
        notificationService.onTicketWritten(cmd, before, store.findById(ticketId));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketWriteResult submitAndSuggest(TicketCommand cmd, Long operatorId) {
        cmd.op(TicketOperation.SUBMIT).role(TicketRole.REPORTER).operator(operatorId);
        TicketWriteResult submitted = translate(() -> writeService.execute(cmd));
        // 相同 requestId 重复提交：回放首次结果，不再重复生成建议/推进状态
        if (submitted.isReplayed()) {
            return submitted;
        }

        // 调 C 的建议引擎生成建议（C 在同一事务内 insert ai_suggestion）
        Ticket ticket = new Ticket();
        ticket.setId(submitted.getTicketId());
        ticket.setTitle(cmd.getTitle());
        ticket.setDescription(cmd.getDescription());
        AiSuggestion suggestion = suggestionService.generateOnSubmit(ticket);
        notificationService.notifyDispatchers("NEW_TICKET", "新工单待分派",
                "新工单「" + cmd.getTitle() + "」已提交，AI 建议已生成，请确认分派",
                submitted.getTicketId());

        // 提交后把状态推进到 AI_SUGGESTED
        TicketCommand suggest = new TicketCommand()
                .op(TicketOperation.AI_SUGGEST)
                .ticket(submitted.getTicketId())
                .req(cmd.getRequestId() + ":suggest")
                .reason(suggestion == null ? "建议引擎降级，请人工派单" : suggestion.getReason());
        return translate(() -> writeService.execute(suggest));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketWriteResult adopt(Long ticketId, Long engineerId, Long operatorId) {
        TicketCommand cmd = new TicketCommand()
                .op(TicketOperation.ADOPT)
                .ticket(ticketId)
                .req("adopt:" + ticketId + ":" + System.nanoTime())
                .operator(operatorId)
                .role(TicketRole.DISPATCHER)
                .target(engineerId);
        // 先让 C 标记建议已采纳（返回 0 表示降级空建议，不能走采纳）
        if (suggestionService.markAdopted(ticketId) == 0) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "无可用 AI 建议或建议已降级，请走人工派单");
        }
        TicketWriteResult r = translate(() -> writeService.execute(cmd));
        notificationService.onTicketWritten(cmd, null, store.findById(ticketId));
        return r;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketWriteResult verify(Long ticketId, String requestId, Integer score,
                                   RoleCode role, Long operatorId) {
        TicketCommand cmd = new TicketCommand()
                .op(TicketOperation.ACCEPTANCE_PASS)
                .ticket(ticketId)
                .req(requestId);
        TicketWriteResult result = write(cmd, role, operatorId);
        if (score != null) {
            ratingService.rate(ticketId, score);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketWriteResult reject(Long ticketId, String reason, Long operatorId) {
        TicketCommand cmd = new TicketCommand()
                .op(TicketOperation.REJECT)
                .ticket(ticketId)
                .req("reject:" + ticketId + ":" + System.nanoTime())
                .operator(operatorId)
                .role(TicketRole.DISPATCHER)
                .reason(reason);
        suggestionService.markRejected(ticketId, reason);
        return translate(() -> writeService.execute(cmd));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void editBasicInfo(Long ticketId, EditTicketDTO dto, Long operatorId) {
        ticketEditService.editBasicInfo(ticketId, dto, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketWriteResult autoReassign(Long ticketId, Long engineerId, Long operatorId) {
        TicketCommand recall = new TicketCommand()
                .op(TicketOperation.RECALL)
                .ticket(ticketId)
                .req("auto-recall:" + ticketId + ":" + System.nanoTime())
                .role(TicketRole.DISPATCHER)
                .operator(operatorId)
                .reason("接单超时，系统自动改派");
        write(recall, RoleCode.DISPATCHER, operatorId);

        TicketCommand assign = new TicketCommand()
                .op(TicketOperation.ASSIGN)
                .ticket(ticketId)
                .req("auto-assign:" + ticketId + ":" + System.nanoTime())
                .role(TicketRole.DISPATCHER)
                .operator(operatorId)
                .target(engineerId)
                .reason("接单超时，系统自动改派");
        return write(assign, RoleCode.DISPATCHER, operatorId);
    }

    @Override
    public List<TicketOperation> availableOperations(Long ticketId, TicketRole role) {
        return writeService.availableOperations(ticketId, role);
    }

    /** 把核心层的异常转成 A 的 BizException，交给 A 的全局异常处理器统一返回。 */
    private TicketWriteResult translate(SupplierWithException<TicketWriteResult> action) {
        try {
            return action.get();
        } catch (IllegalTransitionException e) {
            // 非法流转属于业务规则不允许，按文档约定返回 400
            throw new BizException(ResultCode.PARAM_ERROR, e.getMessage());
        } catch (TicketWriteService.ForbiddenException e) {
            throw new BizException(ResultCode.FORBIDDEN, e.getMessage());
        } catch (TicketWriteService.ConflictException e) {
            throw new BizException(1000, e.getMessage());
        } catch (TicketWriteService.NotFoundException e) {
            throw new BizException(ResultCode.NOT_FOUND, e.getMessage());
        } catch (IllegalArgumentException e) {
            throw new BizException(ResultCode.PARAM_ERROR, e.getMessage());
        }
    }

    /** A 只有 3 种角色，与核心层一一对应。 */
    private static TicketRole mapRole(RoleCode role) {
        if (role == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return TicketRole.fromCode(role.name());
    }

    @FunctionalInterface
    private interface SupplierWithException<T> {
        T get();
    }
}
