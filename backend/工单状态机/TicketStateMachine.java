package modules.ticket;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * 工单状态机：把"合法流转矩阵"变成代码，是 B 部分所有写接口的总闸门。
 *
 * 用法（在 Service 里）：
 *   ticketStateMachine.require(current.getStatus(), to, operation, role);
 *   // 校验通过后再改状态、写日志、提交事务
 *
 * 说明：矩阵是静态数据，不依赖 Spring，可单独 new 出来跑单测。
 */
public final class TicketStateMachine {

    /** 一条合法流转规则：from 允许为 null，表示"新建工单"。 */
    public static final class Rule {
        private final TicketStatus from;
        private final TicketStatus to;
        private final TicketOperation operation;
        private final Set<TicketRole> roles;

        public Rule(TicketStatus from, TicketStatus to, TicketOperation operation, TicketRole... roles) {
            this.from = from;
            this.to = to;
            this.operation = operation;
            this.roles = roles.length == 0
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(EnumSet.copyOf(Arrays.asList(roles)));
        }

        public TicketStatus getFrom() {
            return from;
        }

        public TicketStatus getTo() {
            return to;
        }

        public TicketOperation getOperation() {
            return operation;
        }

        public Set<TicketRole> getRoles() {
            return roles;
        }

        @Override
        public String toString() {
            String f = from == null ? "新建" : from.getCode();
            String r = roles.isEmpty() ? "系统" : roles.toString();
            return f + " --" + operation.getLabel() + "[" + r + "]--> " + to.getCode();
        }
    }

    private static final List<Rule> RULES = buildRules();

    private static List<Rule> buildRules() {
        List<Rule> rules = new ArrayList<>();
        Set<TicketRole> reporterAndAdmin = EnumSet.of(TicketRole.REPORTER, TicketRole.ADMIN);

        rules.add(new Rule(null, TicketStatus.SUBMITTED, TicketOperation.SUBMIT, TicketRole.REPORTER));
        rules.add(new Rule(TicketStatus.SUBMITTED, TicketStatus.AI_SUGGESTED, TicketOperation.AI_SUGGEST));
        rules.add(new Rule(TicketStatus.AI_SUGGESTED, TicketStatus.ASSIGNED, TicketOperation.ADOPT, TicketRole.DISPATCHER));
        rules.add(new Rule(TicketStatus.AI_SUGGESTED, TicketStatus.SUBMITTED, TicketOperation.REJECT, TicketRole.DISPATCHER));
        rules.add(new Rule(TicketStatus.SUBMITTED, TicketStatus.ASSIGNED, TicketOperation.ASSIGN, TicketRole.DISPATCHER));
        rules.add(new Rule(TicketStatus.AI_SUGGESTED, TicketStatus.ASSIGNED, TicketOperation.ASSIGN, TicketRole.DISPATCHER));
        rules.add(new Rule(TicketStatus.ASSIGNED, TicketStatus.PROCESSING, TicketOperation.ACCEPT, TicketRole.ENGINEER));
        rules.add(new Rule(TicketStatus.PROCESSING, TicketStatus.PROCESSING, TicketOperation.SUBMIT_RESULT, TicketRole.ENGINEER));
        rules.add(new Rule(TicketStatus.PROCESSING, TicketStatus.PROCESSING, TicketOperation.APPEND_RECORD,
                TicketRole.ENGINEER, TicketRole.DISPATCHER, TicketRole.ADMIN));
        rules.add(new Rule(TicketStatus.PROCESSING, TicketStatus.CLOSED, TicketOperation.ACCEPTANCE_PASS,
                reporterAndAdmin.toArray(new TicketRole[0])));
        rules.add(new Rule(TicketStatus.PROCESSING, TicketStatus.PROCESSING, TicketOperation.ACCEPTANCE_REJECT,
                reporterAndAdmin.toArray(new TicketRole[0])));

        for (TicketStatus from : TicketStatus.values()) {
            if (!from.isTerminal()) {
                rules.add(new Rule(from, TicketStatus.CLOSED, TicketOperation.FORCE_CLOSE,
                        TicketRole.ADMIN));
            }
        }
        return Collections.unmodifiableList(rules);
    }

    /** 只判断状态对是否合法，不做角色校验。 */
    public boolean canTransition(TicketStatus from, TicketStatus to, TicketOperation operation) {
        return findRule(from, to, operation) != null;
    }

    /** 判断"状态 + 操作 + 角色"三者是否都合法。 */
    public boolean canTransition(TicketStatus from, TicketStatus to,
                                 TicketOperation operation, TicketRole role) {
        Rule rule = findRule(from, to, operation);
        if (rule == null) {
            return false;
        }
        return rule.getRoles().isEmpty() || rule.getRoles().contains(role);
    }

    /** 写接口统一入口：不合法直接抛异常，阻断后续写库。 */
    public void require(TicketStatus from, TicketStatus to,
                        TicketOperation operation, TicketRole role) {
        if (from != null && from.isTerminal()) {
            throw new IllegalTransitionException(from, to, operation, role, "终态不允许再流转");
        }
        Rule rule = findRule(from, to, operation);
        if (rule == null) {
            throw new IllegalTransitionException(from, to, operation, role,
                    "该操作不存在于此状态，合法操作见流转矩阵");
        }
        if (!rule.getRoles().isEmpty() && !rule.getRoles().contains(role)) {
            throw new IllegalTransitionException(from, to, operation, role,
                    "角色无权限执行此操作，允许角色：" + rule.getRoles());
        }
    }

    /** 查询某状态下某角色可执行的操作，可用于前端按钮权限。 */
    public List<TicketOperation> availableOperations(TicketStatus from, TicketRole role) {
        List<TicketOperation> result = new ArrayList<>();
        for (Rule rule : RULES) {
            if (rule.getFrom() == from
                    && (rule.getRoles().isEmpty() || rule.getRoles().contains(role))
                    && !result.contains(rule.getOperation())) {
                result.add(rule.getOperation());
            }
        }
        return result;
    }

    public List<Rule> getRules() {
        return RULES;
    }

    private Rule findRule(TicketStatus from, TicketStatus to, TicketOperation operation) {
        for (Rule rule : RULES) {
            if (rule.getFrom() == from && rule.getTo() == to && rule.getOperation() == operation) {
                return rule;
            }
        }
        return null;
    }

    public TicketStateMachine() {
    }
}
