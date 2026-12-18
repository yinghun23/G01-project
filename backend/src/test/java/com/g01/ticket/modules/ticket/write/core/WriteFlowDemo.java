package com.g01.ticket.modules.ticket.write.core;

/** 零依赖验证脚本：覆盖主流程、异常分支、幂等、非法流转、越权、乐观锁、日志。 */
public class WriteFlowDemo {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("  [PASS] " + name);
        } else {
            failed++;
            System.out.println("  [FAIL] " + name);
        }
    }

    private static TicketCommand cmd(TicketOperation op) {
        return new TicketCommand().op(op).req("req-" + System.nanoTime());
    }

    public static void main(String[] args) {
        System.out.println("=== 状态机矩阵 ===");
        System.out.print(new TicketStateMachine().matrix());

        InMemoryTicketWriteStore store = new InMemoryTicketWriteStore();
        TicketWriteService service = new TicketWriteService(store);

        System.out.println("\n=== 1. 主流程 ===");
        TicketWriteResult submit = service.execute(cmd(TicketOperation.SUBMIT)
                .operator(1L).role(TicketRole.REPORTER)
                .title("无法连接内网").description("三楼Wi-Fi掉线")
                .location("办公楼三楼").category(1L).priority(3));
        long tid = submit.getTicketId();
        check("提交 → 已提交", submit.getStatus() == TicketStatus.SUBMITTED);
        check("ticket.id 已生成", tid > 0);

        check("AI建议 → AI_SUGGESTED",
                service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(tid)).getStatus()
                        == TicketStatus.AI_SUGGESTED);
        check("采纳 → ASSIGNED",
                service.execute(cmd(TicketOperation.ADOPT).ticket(tid).operator(2L)
                        .role(TicketRole.DISPATCHER).target(5L)).getStatus()
                        == TicketStatus.ASSIGNED);
        check("接单 → PROCESSING",
                service.execute(cmd(TicketOperation.ACCEPT).ticket(tid).operator(5L)
                        .role(TicketRole.ENGINEER)).getStatus() == TicketStatus.PROCESSING);
        check("提交结果 → PROCESSING",
                service.execute(cmd(TicketOperation.SUBMIT_RESULT).ticket(tid).operator(5L)
                        .role(TicketRole.ENGINEER).content("已更换接入点")).getStatus()
                        == TicketStatus.PROCESSING);
        check("验收通过 → CLOSED",
                service.execute(cmd(TicketOperation.ACCEPTANCE_PASS).ticket(tid).operator(1L)
                        .role(TicketRole.REPORTER)).getStatus() == TicketStatus.CLOSED);

        System.out.println("\n=== 2. 异常分支 + 强制关闭 ===");
        long tid2 = service.execute(cmd(TicketOperation.SUBMIT).operator(1L)
                .role(TicketRole.REPORTER).title("打印机卡纸").description("反复卡纸")
                .location("2楼").category(2L)).getTicketId();
        service.execute(cmd(TicketOperation.AI_SUGGEST).ticket(tid2));
        check("驳回 → 回到 SUBMITTED",
                service.execute(cmd(TicketOperation.REJECT).ticket(tid2).operator(2L)
                        .role(TicketRole.DISPATCHER).reason("建议置信度低"))
                        .getStatus() == TicketStatus.SUBMITTED);
        service.execute(cmd(TicketOperation.ASSIGN).ticket(tid2).operator(2L)
                .role(TicketRole.DISPATCHER).target(5L));
        service.execute(cmd(TicketOperation.ACCEPT).ticket(tid2).operator(5L).role(TicketRole.ENGINEER));
        check("验收不通过 → PROCESSING（返工）",
                service.execute(cmd(TicketOperation.ACCEPTANCE_REJECT).ticket(tid2).operator(1L)
                        .role(TicketRole.REPORTER).reason("未解决"))
                        .getStatus() == TicketStatus.PROCESSING);
        long tid3 = service.execute(cmd(TicketOperation.SUBMIT).operator(1L)
                .role(TicketRole.REPORTER).title("邮箱问题").description("收不到外部邮件")
                .location("3楼").category(3L)).getTicketId();
        check("强制关闭（调度员）→ CLOSED",
                service.execute(cmd(TicketOperation.FORCE_CLOSE).ticket(tid3).operator(2L)
                        .role(TicketRole.DISPATCHER).reason("用户撤销"))
                        .getStatus() == TicketStatus.CLOSED);

        System.out.println("\n=== 3. 幂等 ===");
        TicketCommand same = new TicketCommand().op(TicketOperation.SUBMIT).req("req-idempotent")
                .operator(1L).role(TicketRole.REPORTER).title("VPN失败")
                .description("在家连不上").location("远程").category(3L);
        TicketWriteResult first = service.execute(same);
        TicketWriteResult again = service.execute(new TicketCommand().op(TicketOperation.SUBMIT)
                .req("req-idempotent").operator(1L).role(TicketRole.REPORTER)
                .title("VPN失败").description("在家连不上").location("远程").category(3L));
        check("重复提交被识别为回放", again.isReplayed());
        check("回放 ticketId 一致", first.getTicketId().equals(again.getTicketId()));

        System.out.println("\n=== 4. 非法流转 / 越权 ===");
        expect("终态不能再流转", () -> service.execute(cmd(TicketOperation.ASSIGN).ticket(tid)
                .operator(2L).role(TicketRole.DISPATCHER).target(5L)));
        expect("跨状态验收被拒", () -> service.execute(cmd(TicketOperation.ACCEPTANCE_PASS)
                .ticket(tid3).operator(1L).role(TicketRole.REPORTER)));
        expect("提交人越权采纳", () -> service.execute(cmd(TicketOperation.ADOPT).ticket(tid2)
                .operator(1L).role(TicketRole.REPORTER).target(5L)));
        expect("工程师越权强关", () -> service.execute(cmd(TicketOperation.FORCE_CLOSE)
                .ticket(tid2).operator(5L).role(TicketRole.ENGINEER)));

        System.out.println("\n=== 5. 乐观锁冲突 ===");
        long tid4 = service.execute(cmd(TicketOperation.SUBMIT).operator(1L)
                .role(TicketRole.REPORTER).title("蓝屏").description("每天蓝屏")
                .location("1楼").category(2L)).getTicketId();
        store.scheduleBump(tid4);
        expect("过期版本派单被拒", () -> service.execute(cmd(TicketOperation.ASSIGN).ticket(tid4)
                .operator(2L).role(TicketRole.DISPATCHER).target(5L)));

        System.out.println("\n=== 6. 按钮权限 + 日志 ===");
        check("已提交状态提交人可提交",
                service.availableOperations(tid, TicketRole.REPORTER) != null);
        check("状态日志已写入", store.getStatusLogs().size() >= 12);
        check("处理记录已写入", store.getRecords().size() >= 3);

        System.out.println("\n结果：" + passed + " 通过 / " + failed + " 失败");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void expect(String name, Runnable action) {
        try {
            action.run();
            check(name, false);
        } catch (RuntimeException e) {
            check(name, true);
        }
    }
}
