package com.g01.ticket.modules.ticket.write.core;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单写操作核心流程（零 Spring 依赖，可本机直接编译验证）。
 *
 * 固定顺序：
 *   1. 参数校验 + 幂等检查（ticket.request_id 唯一键，真实 schema 已内置 uk_request_id）
 *   2. 读当前状态 + 版本号
 *   3. 状态机校验（非法流转 + 越权）
 *   4. 乐观锁 CAS 更新（version 不匹配即失败）
 *   5. 每次流转写 ticket_status_log；写内容的操作写 ticket_record
 *
 * Spring 适配层用 @Transactional 包住第 2~5 步，保证原子性。
 */
public class TicketWriteService {

    private final TicketWriteStore store;
    private final TicketStateMachine stateMachine;

    public TicketWriteService(TicketWriteStore store) {
        this(store, new TicketStateMachine());
    }

    public TicketWriteService(TicketWriteStore store, TicketStateMachine stateMachine) {
        this.store = store;
        this.stateMachine = stateMachine;
    }

    /** 10 个写接口的统一入口。 */
    public TicketWriteResult execute(TicketCommand cmd) {
        cmd.validate();

        // 1. 幂等：重复 requestId 直接回放首次结果（唯一键由 ticket 表保证）
        if (cmd.getOperation() == TicketOperation.SUBMIT) {
            TicketRow existing = store.findByRequestId(cmd.getRequestId());
            if (existing != null) {
                return TicketWriteResult.replay(existing.getId(),
                        TicketStatus.fromCode(existing.getStatus()), existing.getVersion());
            }
        }

        return doWrite(cmd);
    }

    private TicketWriteResult doWrite(TicketCommand cmd) {
        // 2. 读当前状态 + 版本
        TicketRow current = null;
        TicketStatus from = null;
        if (cmd.getOperation() != TicketOperation.SUBMIT) {
            current = store.findById(cmd.getTicketId());
            if (current == null) {
                throw new NotFoundException("工单不存在：" + cmd.getTicketId());
            }
            from = TicketStatus.fromCode(current.getStatus());
        }

        TicketStatus to = targetStatus(cmd.getOperation());

        // 3. 状态机闸门
        stateMachine.require(from, to, cmd.getOperation(), cmd.getRole());

        // 3.5 归属校验（防水平越权）：工程师只能操作派给自己的工单，验收只能由提交人本人完成
        checkOwnership(cmd, current);

        // 3.6 派单/采纳前校验目标工程师：必须存在、在岗、未满载
        if (cmd.getOperation() == TicketOperation.ADOPT
                || cmd.getOperation() == TicketOperation.ASSIGN) {
            checkAssigneeAvailable(cmd.getTargetId());
        }

        Long ticketId;
        int newVersion;

        // 4. CAS 更新
        if (cmd.getOperation() == TicketOperation.SUBMIT) {
            TicketRow fresh = new TicketRow();
            fresh.setTitle(cmd.getTitle());
            fresh.setDescription(cmd.getDescription());
            fresh.setLocation(cmd.getLocation());
            fresh.setCategoryId(cmd.getCategoryId());
            fresh.setPriority(cmd.getPriority() == null ? 2 : cmd.getPriority());
            fresh.setStatus(to.getCode());
            fresh.setReporterId(cmd.getOperatorId());
            fresh.setRequestId(cmd.getRequestId());
            fresh.setSubmitTime(LocalDateTime.now());
            fresh.setVersion(0);
            try {
                ticketId = store.insert(fresh);
            } catch (TicketWriteStore.DuplicateRequestException e) {
                TicketRow first = store.findByRequestId(cmd.getRequestId());
                if (first != null) {
                    return TicketWriteResult.replay(first.getId(),
                            TicketStatus.fromCode(first.getStatus()), first.getVersion());
                }
                throw e;
            }
            newVersion = 0;
        } else {
            TicketRow patch = buildPatch(cmd, current);
            int rows = store.updateWithVersion(current.getId(), current.getVersion(), patch);
            if (rows == 0) {
                throw new ConflictException(
                        "乐观锁冲突：工单 " + cmd.getTicketId() + " 已被他人修改，请刷新后重试");
            }
            ticketId = current.getId();
            newVersion = current.getVersion() + 1;
        }

        // 4.5 回收订单：CAS 已把 version +1，此处同事务清空处理人及派单/接单/完成时间
        if (cmd.getOperation() == TicketOperation.RECALL) {
            store.clearAssignment(ticketId, newVersion);
        }

        // 4.6 工程师负载：派单/采纳 +1；回收、验收关闭、强制关闭 -1（与状态更新同一事务）
        adjustEngineerLoad(cmd, current);

        // 5. 状态日志：每次流转都写（含自环）；操作类型写进 remark
        String remark = cmd.getReason() != null
                ? cmd.getOperation().getCode() + "：" + cmd.getReason()
                : cmd.getOperation().getCode();
        // AI 建议为系统内部流转，没有登录用户；用提交人兜底，避免 NOT NULL 列写入 null
        Long logOperator = cmd.getOperatorId() != null
                ? cmd.getOperatorId()
                : (current != null ? current.getReporterId() : 0L);
        store.insertStatusLog(ticketId, from, to, cmd.getOperation(),
                logOperator, cmd.getRole(), remark);

        // 处理记录：只有写内容的操作写 ticket_record（action 字段）
        if (needRecord(cmd.getOperation())) {
            store.insertRecord(ticketId, cmd.getOperation(), cmd.getOperatorId(), recordContent(cmd));
        }

        return TicketWriteResult.ok(ticketId, to, newVersion);
    }

    /**
     * 数据归属校验。
     * <p>角色校验只回答"这类人能做什么"，这里回答"这个人能操作哪张单"：
     * 接单/提交结果/追加记录必须是该工单的 assignee；验收/返工必须是 reporter（调度员除外）。</p>
     */
    private void checkOwnership(TicketCommand cmd, TicketRow current) {
        if (current == null || cmd.getRole() == null || cmd.getOperatorId() == null) {
            return;
        }
        TicketOperation op = cmd.getOperation();
        boolean engineerAction = op == TicketOperation.ACCEPT
                || op == TicketOperation.SUBMIT_RESULT
                || op == TicketOperation.APPEND_RECORD;
        if (engineerAction) {
            if (!cmd.getOperatorId().equals(current.getAssigneeId())) {
                throw new ForbiddenException("该工单未派给你，无权执行「" + op.getCode() + "」");
            }
            return;
        }
        boolean reporterAction = op == TicketOperation.ACCEPTANCE_PASS
                || op == TicketOperation.ACCEPTANCE_REJECT;
        if (reporterAction) {
            if (cmd.getRole() == TicketRole.DISPATCHER) {
                return;
            }
            if (!cmd.getOperatorId().equals(current.getReporterId())) {
                throw new ForbiddenException("只有提交人本人可以验收该工单");
            }
        }
    }

    /** 派单校验：目标工程师必须存在、在岗且 current_load < capacity。 */
    private void checkAssigneeAvailable(Long engineerUserId) {
        if (engineerUserId == null) {
            throw new IllegalArgumentException("必须指定工程师");
        }
        TicketWriteStore.EngineerSlot slot = store.findEngineerSlot(engineerUserId);
        if (slot == null) {
            throw new IllegalArgumentException("目标工程师不存在：" + engineerUserId);
        }
        if (slot.onDuty() == null || slot.onDuty() != 1) {
            throw new IllegalArgumentException("目标工程师当前不在岗，无法派单");
        }
        int capacity = slot.capacity() == null ? 0 : slot.capacity();
        int load = slot.currentLoad() == null ? 0 : slot.currentLoad();
        if (load >= capacity) {
            throw new IllegalArgumentException("目标工程师已满载（" + load + "/" + capacity + "），无法派单");
        }
    }

    /** 操作 → 唯一目标状态，与状态机矩阵严格一致。 */
    public static TicketStatus targetStatus(TicketOperation operation) {
        switch (operation) {
            case SUBMIT:
            case REJECT:
            case RECALL:
                return TicketStatus.SUBMITTED;
            case AI_SUGGEST:
                return TicketStatus.AI_SUGGESTED;
            case ADOPT:
            case ASSIGN:
                return TicketStatus.ASSIGNED;
            case ACCEPT:
            case SUBMIT_RESULT:
            case APPEND_RECORD:
            case ACCEPTANCE_REJECT:
                return TicketStatus.PROCESSING;
            case ACCEPTANCE_PASS:
            case FORCE_CLOSE:
                return TicketStatus.CLOSED;
            default:
                throw new IllegalArgumentException("未知操作：" + operation);
        }
    }

    /** 增量更新：只设置本次操作真正要改的字段，字段全部对齐真实 schema。 */
    private TicketRow buildPatch(TicketCommand cmd, TicketRow current) {
        TicketRow patch = new TicketRow();
        switch (cmd.getOperation()) {
            case ADOPT:
            case ASSIGN:
                // 采纳建议：targetId 来自 C 的 AiSuggestion.suggestedEngineerId
                patch.setAssigneeId(cmd.getTargetId());
                patch.setAssignTime(LocalDateTime.now());
                break;
            case ACCEPT:
                patch.setAcceptTime(LocalDateTime.now());
                break;
            case SUBMIT_RESULT:
                patch.setFinishTime(LocalDateTime.now());
                break;
            case ACCEPTANCE_REJECT:
                patch.setReworkCount((current.getReworkCount() == null ? 0 : current.getReworkCount()) + 1);
                break;
            case ACCEPTANCE_PASS:
            case FORCE_CLOSE:
                patch.setCloseTime(LocalDateTime.now());
                break;
            case AI_SUGGEST:
            case REJECT:
            case APPEND_RECORD:
            default:
                // 建议与驳回：C 写 ai_suggestion 表；本表只改状态
                break;
        }
        patch.setStatus(targetStatus(cmd.getOperation()).getCode());
        return patch;
    }

    private static boolean needRecord(TicketOperation operation) {
        return operation == TicketOperation.SUBMIT
                || operation == TicketOperation.ADOPT
                || operation == TicketOperation.REJECT
                || operation == TicketOperation.ASSIGN
                || operation == TicketOperation.SUBMIT_RESULT
                || operation == TicketOperation.APPEND_RECORD
                || operation == TicketOperation.ACCEPTANCE_REJECT
                || operation == TicketOperation.ACCEPTANCE_PASS
                || operation == TicketOperation.FORCE_CLOSE
                || operation == TicketOperation.RECALL;
    }

    /** 处理记录文字：优先用提交的 content / reason，没有则按操作生成默认文案。 */
    private static String recordContent(TicketCommand cmd) {
        if (cmd.getContent() != null) {
            return cmd.getContent();
        }
        if (cmd.getReason() != null) {
            return cmd.getReason();
        }
        switch (cmd.getOperation()) {
            case SUBMIT:
                return "提交工单：" + (cmd.getTitle() == null ? "" : cmd.getTitle());
            case ADOPT:
                return "采纳 AI 建议并派单";
            case ASSIGN:
                return "人工派单";
            case ACCEPTANCE_PASS:
                return "验收通过，工单关闭";
            case FORCE_CLOSE:
                return "调度员强制关闭";
            default:
                return cmd.getOperation().getCode();
        }
    }

    /** 工程师负载随派单/回收/关闭变化；工单未派处理人时跳过。 */
    private void adjustEngineerLoad(TicketCommand cmd, TicketRow current) {
        switch (cmd.getOperation()) {
            case ADOPT:
            case ASSIGN:
                if (cmd.getTargetId() != null) {
                    store.adjustEngineerLoad(cmd.getTargetId(), 1);
                }
                break;
            case RECALL:
            case ACCEPTANCE_PASS:
            case FORCE_CLOSE:
                if (current != null && current.getAssigneeId() != null) {
                    store.adjustEngineerLoad(current.getAssigneeId(), -1);
                }
                break;
            default:
                break;
        }
    }

    /** 读接口：当前状态下当前角色可执行的按钮。 */
    public List<TicketOperation> availableOperations(Long ticketId, TicketRole role) {
        TicketRow ticket = store.findById(ticketId);
        if (ticket == null) {
            throw new NotFoundException("工单不存在：" + ticketId);
        }
        return stateMachine.availableOperations(TicketStatus.fromCode(ticket.getStatus()), role);
    }

    public static final class NotFoundException extends RuntimeException {
        public NotFoundException(String message) { super(message); }
    }

    public static final class ConflictException extends RuntimeException {
        public ConflictException(String message) { super(message); }
    }

    public static final class ForbiddenException extends RuntimeException {
        public ForbiddenException(String message) { super(message); }
    }
}
