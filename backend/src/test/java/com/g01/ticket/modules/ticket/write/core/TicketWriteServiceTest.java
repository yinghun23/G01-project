package com.g01.ticket.modules.ticket.write.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 工单写流程单元测试：覆盖 5 状态主流程、异常分支、幂等、非法流转、越权、乐观锁、日志。 */
class TicketWriteServiceTest {

    private InMemoryTicketWriteStore store;
    private TicketWriteService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryTicketWriteStore();
        service = new TicketWriteService(store);
    }

    private TicketCommand cmd(TicketOperation op) {
        return new TicketCommand().op(op).req("req-" + System.nanoTime());
    }

    private long submit() {
        return service.execute(cmd(TicketOperation.SUBMIT)
                .operator(1L).role(TicketRole.REPORTER)
                .title("无法连接内网").description("三楼Wi-Fi掉线")
                .location("办公楼三楼").category(1L).priority(3)).getTicketId();
    }

    @Test
    @DisplayName("5状态主流程：提交 → AI建议 → 采纳 → 接单 → 结果 → 验收关闭")
    void mainFlow() {
        long id = submit();
        assertEquals(TicketStatus.SUBMITTED, TicketStatus.fromCode(store.findById(id).getStatus()));

        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(id));
        assertEquals(TicketStatus.AI_SUGGESTED,
                TicketStatus.fromCode(store.findById(id).getStatus()));

        service.execute(cmd(TicketOperation.ADOPT).ticket(id).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));
        assertEquals(TicketStatus.ASSIGNED, TicketStatus.fromCode(store.findById(id).getStatus()));
        assertEquals(5L, store.findById(id).getAssigneeId());

        service.execute(cmd(TicketOperation.ACCEPT).ticket(id).operator(5L).role(TicketRole.ENGINEER));
        assertEquals(TicketStatus.PROCESSING, TicketStatus.fromCode(store.findById(id).getStatus()));

        service.execute(cmd(TicketOperation.SUBMIT_RESULT).ticket(id).operator(5L)
                .role(TicketRole.ENGINEER).content("已更换接入点"));
        assertEquals(TicketStatus.PROCESSING, TicketStatus.fromCode(store.findById(id).getStatus()));

        service.execute(cmd(TicketOperation.ACCEPTANCE_PASS).ticket(id).operator(1L)
                .role(TicketRole.REPORTER));
        assertEquals(TicketStatus.CLOSED, TicketStatus.fromCode(store.findById(id).getStatus()));
    }

    @Test
    @DisplayName("异常分支：驳回AI建议回流 + 验收不通过返工 + 调度员强制关闭")
    void exceptionBranches() {
        long id = submit();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(id));

        TicketWriteResult rejected = service.execute(cmd(TicketOperation.REJECT)
                .ticket(id).operator(2L).role(TicketRole.DISPATCHER).reason("置信度低"));
        assertEquals(TicketStatus.SUBMITTED, rejected.getStatus());

        service.execute(cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));
        service.execute(cmd(TicketOperation.ACCEPT).ticket(id).operator(5L).role(TicketRole.ENGINEER));
        service.execute(cmd(TicketOperation.ACCEPTANCE_REJECT).ticket(id).operator(1L)
                .role(TicketRole.REPORTER).reason("未解决"));
        assertEquals(TicketStatus.PROCESSING, TicketStatus.fromCode(store.findById(id).getStatus()));
        assertEquals(1, store.findById(id).getReworkCount());

        long id2 = submit();
        assertEquals(TicketStatus.CLOSED,
                service.execute(cmd(TicketOperation.FORCE_CLOSE).ticket(id2).operator(2L)
                        .role(TicketRole.DISPATCHER).reason("用户撤销")).getStatus());
    }

    @Test
    @DisplayName("幂等：相同 requestId 重复提交回放首次结果，不重复建单")
    void idempotency() {
        TicketCommand first = new TicketCommand().op(TicketOperation.SUBMIT).req("req-idem")
                .operator(1L).role(TicketRole.REPORTER).title("VPN失败")
                .description("连不上").location("远程").category(3L);
        TicketCommand second = new TicketCommand().op(TicketOperation.SUBMIT).req("req-idem")
                .operator(1L).role(TicketRole.REPORTER).title("VPN失败")
                .description("连不上").location("远程").category(3L);

        TicketWriteResult r1 = service.execute(first);
        TicketWriteResult r2 = service.execute(second);

        assertFalse(r1.isReplayed());
        assertTrue(r2.isReplayed());
        assertEquals(r1.getTicketId(), r2.getTicketId());
    }

    @Test
    @DisplayName("非法流转与越权：终态拒流转、跨状态验收、提交人采纳、工程师强关")
    void illegalAndForbidden() {
        long closed = submit();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(closed));
        service.execute(cmd(TicketOperation.ASSIGN).ticket(closed).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));
        service.execute(cmd(TicketOperation.ACCEPT).ticket(closed).operator(5L).role(TicketRole.ENGINEER));
        service.execute(cmd(TicketOperation.ACCEPTANCE_PASS).ticket(closed).operator(1L)
                .role(TicketRole.REPORTER));

        assertThrows(IllegalTransitionException.class, () -> service.execute(
                cmd(TicketOperation.ASSIGN).ticket(closed).operator(2L)
                        .role(TicketRole.DISPATCHER).target(5L)));
        assertThrows(IllegalTransitionException.class, () -> service.execute(
                cmd(TicketOperation.ACCEPTANCE_PASS).ticket(closed).operator(1L)
                        .role(TicketRole.REPORTER)));

        long pending = submit();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(pending));
        assertThrows(IllegalTransitionException.class, () -> service.execute(
                cmd(TicketOperation.ADOPT).ticket(pending).operator(1L)
                        .role(TicketRole.REPORTER).target(5L)));
        assertThrows(IllegalTransitionException.class, () -> service.execute(
                cmd(TicketOperation.FORCE_CLOSE).ticket(pending).operator(5L)
                        .role(TicketRole.ENGINEER)));
    }

    @Test
    @DisplayName("防水平越权：非被派工程师不能接单/提交结果，非提交人不能验收")
    void ownershipCheck() {
        long id = submit();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(id));
        service.execute(cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));

        // 不是被派的工程师（5L）不能接单
        assertThrows(TicketWriteService.ForbiddenException.class, () -> service.execute(
                cmd(TicketOperation.ACCEPT).ticket(id).operator(9L).role(TicketRole.ENGINEER)));

        service.execute(cmd(TicketOperation.ACCEPT).ticket(id).operator(5L).role(TicketRole.ENGINEER));

        // 非被派工程师不能提交处理结果
        assertThrows(TicketWriteService.ForbiddenException.class, () -> service.execute(
                cmd(TicketOperation.SUBMIT_RESULT).ticket(id).operator(9L)
                        .role(TicketRole.ENGINEER).content("不是我处理的")));

        // 不是提交人（1L）不能验收
        assertThrows(TicketWriteService.ForbiddenException.class, () -> service.execute(
                cmd(TicketOperation.ACCEPTANCE_PASS).ticket(id).operator(9L)
                        .role(TicketRole.REPORTER)));

        // 3.0 起验收/评价仅由提交人完成，调度员不能再验收
        assertThrows(IllegalTransitionException.class, () -> service.execute(
                cmd(TicketOperation.ACCEPTANCE_PASS).ticket(id).operator(2L)
                        .role(TicketRole.DISPATCHER)));
    }

    @Test
    @DisplayName("乐观锁：读出旧版本后并发更新被拒")
    void optimisticLock() {
        long id = submit();
        store.scheduleBump(id);
        assertThrows(TicketWriteService.ConflictException.class, () -> service.execute(
                cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                        .role(TicketRole.DISPATCHER).target(5L)));
    }

    @Test
    @DisplayName("派单校验：满载/离岗/不存在的工程师不能派单")
    void assigneeAvailability() {
        long id = submit();
        store.putEngineerSlot(7L, 2, 2, 1); // 满载
        store.putEngineerSlot(8L, 5, 0, 0); // 离岗

        assertThrows(IllegalArgumentException.class, () -> service.execute(
                cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                        .role(TicketRole.DISPATCHER).target(7L)));
        assertThrows(IllegalArgumentException.class, () -> service.execute(
                cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                        .role(TicketRole.DISPATCHER).target(8L)));
        assertThrows(IllegalArgumentException.class, () -> service.execute(
                cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                        .role(TicketRole.DISPATCHER).target(99L)));

        // 默认的 5 号工程师在岗且未满载，可以正常派单
        assertEquals(TicketStatus.ASSIGNED, service.execute(
                cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                        .role(TicketRole.DISPATCHER).target(5L)).getStatus());
    }

    @Test
    @DisplayName("状态日志每次流转都写，写内容的操作写处理记录")
    void logsAndRecords() {
        long id = submit();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(id));
        service.execute(cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));
        service.execute(cmd(TicketOperation.ACCEPT).ticket(id).operator(5L).role(TicketRole.ENGINEER));
        service.execute(cmd(TicketOperation.SUBMIT_RESULT).ticket(id).operator(5L)
                .role(TicketRole.ENGINEER).content("已修复"));

        assertTrue(store.getStatusLogs().size() >= 5);
        // 提交(T1)、派单(T5)、提交结果(T7) 都要写处理记录
        assertEquals(3, store.getRecords().size());
        assertTrue(store.getRecords().stream().anyMatch(r -> r.contains("SUBMIT_RESULT")));
        assertTrue(store.getRecords().stream().anyMatch(r -> r.contains("|SUBMIT|")));
        assertTrue(store.getRecords().stream().anyMatch(r -> r.contains("|ASSIGN|")));
    }

    @Test
    @DisplayName("工程师负载：派单 +1，验收关闭 -1")
    void engineerLoad() {
        long id = submit();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(id));
        service.execute(cmd(TicketOperation.ASSIGN).ticket(id).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));
        service.execute(cmd(TicketOperation.ACCEPT).ticket(id).operator(5L).role(TicketRole.ENGINEER));
        service.execute(cmd(TicketOperation.ACCEPTANCE_PASS).ticket(id).operator(1L)
                .role(TicketRole.REPORTER));

        assertEquals(java.util.List.of("5:1", "5:-1"), store.getLoadAdjustments());
    }
}
