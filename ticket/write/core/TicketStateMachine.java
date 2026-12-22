package com.g01.ticket.modules.ticket.write.core;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工单状态机：维护「什么状态、什么角色、能做什么操作、流转到哪个状态」。
 *
 * 所有写接口的第一道闸门：stateMachine.require(from, to, operation, role)。
 * 合法流转来自作业基线的 5 状态主流程 + 1 条异常分支（验收不通过返工）。
 */
public final class TicketStateMachine {

    private static final class Rule {
        final TicketStatus from;
        final TicketStatus to;
        final TicketOperation operation;
        final Set<TicketRole> roles;

        Rule(TicketStatus from, TicketStatus to, TicketOperation operation, Set<TicketRole> roles) {
            this.from = from;
            this.to = to;
            this.operation = operation;
            this.roles = roles;
        }
    }

    private final Map<TicketStatus, List<Rule>> rulesByFrom = new HashMap<>();

    public TicketStateMachine() {
        Set<TicketRole> reporter = EnumSet.of(TicketRole.REPORTER);
        Set<TicketRole> dispatcher = EnumSet.of(TicketRole.DISPATCHER);
        Set<TicketRole> engineer = EnumSet.of(TicketRole.ENGINEER);
        Set<TicketRole> dispatcherAndEngineer = EnumSet.of(TicketRole.DISPATCHER, TicketRole.ENGINEER);
        Set<TicketRole> reporterAndDispatcher = EnumSet.of(TicketRole.REPORTER, TicketRole.DISPATCHER);
        Set<TicketRole> all = EnumSet.allOf(TicketRole.class);

        // 新建 → 已提交
        add(null, TicketStatus.SUBMITTED, TicketOperation.SUBMIT, reporter);
        // 提交后由 C 的建议引擎生成建议：已提交 → AI建议
        add(TicketStatus.SUBMITTED, TicketStatus.AI_SUGGESTED, TicketOperation.AI_SUGGEST, dispatcher);
        // 采纳建议：AI建议 → 已派单
        add(TicketStatus.AI_SUGGESTED, TicketStatus.ASSIGNED, TicketOperation.ADOPT, dispatcher);
        // 驳回建议：AI建议 → 已提交（回流，带原因）
        add(TicketStatus.AI_SUGGESTED, TicketStatus.SUBMITTED, TicketOperation.REJECT, dispatcher);
        // 人工派单/改派：已提交 或 AI建议 → 已派单
        add(TicketStatus.SUBMITTED, TicketStatus.ASSIGNED, TicketOperation.ASSIGN, dispatcher);
        add(TicketStatus.AI_SUGGESTED, TicketStatus.ASSIGNED, TicketOperation.ASSIGN, dispatcher);
        // 接单：已派单 → 处理中
        add(TicketStatus.ASSIGNED, TicketStatus.PROCESSING, TicketOperation.ACCEPT, engineer);
        // 提交处理结果 / 追加记录：处理中（自环）
        add(TicketStatus.PROCESSING, TicketStatus.PROCESSING, TicketOperation.SUBMIT_RESULT, engineer);
        add(TicketStatus.PROCESSING, TicketStatus.PROCESSING, TicketOperation.APPEND_RECORD, engineer);
        // 验收通过：处理中 → 已关闭（提交人或调度员）
        add(TicketStatus.PROCESSING, TicketStatus.CLOSED, TicketOperation.ACCEPTANCE_PASS, reporterAndDispatcher);
        // 验收不通过：处理中 → 处理中（自环回流，异常分支）
        add(TicketStatus.PROCESSING, TicketStatus.PROCESSING, TicketOperation.ACCEPTANCE_REJECT, reporterAndDispatcher);
        // 回收订单：已派单/处理中 → 已提交（清空处理人，重新进入待派单池）
        add(TicketStatus.ASSIGNED, TicketStatus.SUBMITTED, TicketOperation.RECALL, dispatcher);
        add(TicketStatus.PROCESSING, TicketStatus.SUBMITTED, TicketOperation.RECALL, dispatcher);
        // 强制关闭：任意非终态 → 已关闭（A 无 ADMIN，由调度员执行）
        for (TicketStatus from : TicketStatus.values()) {
            if (!from.isTerminal()) {
                add(from, TicketStatus.CLOSED, TicketOperation.FORCE_CLOSE, dispatcher);
            }
        }
        // 保留 all/dispatcherAndEngineer 供扩展，避免编译器提示未使用
        if (all.isEmpty() || dispatcherAndEngineer.isEmpty()) {
            throw new IllegalStateException("empty role set");
        }
    }

    private void add(TicketStatus from, TicketStatus to, TicketOperation op, Set<TicketRole> roles) {
        Rule rule = new Rule(from, to, op, roles);
        rulesByFrom.computeIfAbsent(from, k -> new ArrayList<>()).add(rule);
    }

    /** 校验一次流转是否合法；不合法就抛异常，信息里带「谁、做什么、从哪到哪、为什么」。 */
    public void require(TicketStatus from, TicketStatus to, TicketOperation operation, TicketRole role) {
        if (operation == null) {
            throw new IllegalTransitionException(from, to, null, "操作不能为空");
        }
        List<Rule> candidates = rulesByFrom.getOrDefault(from, List.of());
        for (Rule rule : candidates) {
            if (rule.operation == operation && rule.to == to) {
                if (role != null && !rule.roles.contains(role)) {
                    throw new IllegalTransitionException(from, to, operation,
                            "角色 " + role.getLabel() + " 无权执行「" + operation + "」");
                }
                return;
            }
        }
        String reason = from == null
                ? "新建状态只允许 SUBMIT"
                : "状态 " + from.getCode() + " 不允许执行「" + operation + "」流转到 " + to.getCode();
        if (from != null && from.isTerminal()) {
            reason = "终态 " + from.getCode() + " 不允许再流转";
        }
        throw new IllegalTransitionException(from, to, operation, reason);
    }

    /** 前端按钮权限：当前状态下、指定角色能执行哪些操作。 */
    public List<TicketOperation> availableOperations(TicketStatus from, TicketRole role) {
        List<TicketOperation> result = new ArrayList<>();
        for (Rule rule : rulesByFrom.getOrDefault(from, List.of())) {
            if (role == null || rule.roles.contains(role)) {
                if (!result.contains(rule.operation)) {
                    result.add(rule.operation);
                }
            }
        }
        return result;
    }

    /** 打印完整矩阵，便于核对与演示。 */
    public String matrix() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<TicketStatus, List<Rule>> entry : rulesByFrom.entrySet()) {
            for (Rule rule : entry.getValue()) {
                sb.append(String.format("%-14s → %-14s  %-18s  %s%n",
                        rule.from == null ? "(NEW)" : rule.from.getCode(),
                        rule.to.getCode(), rule.operation,
                        rule.roles.toString()));
            }
        }
        return sb.toString();
    }
}
