package com.g01.ticket.modules.ticket.write.core;

import java.util.List;

/**
 * 持久化抽象。核心业务只依赖此接口，Spring 适配层用 MyBatis-Plus 实现，
 * 本机验证用内存实现。字段全部对齐真实 schema（无 type / ai_* / result）。
 */
public interface TicketWriteStore {

    TicketRow findById(Long ticketId);

    /** 按幂等键查工单；用于重复提交回放。 */
    TicketRow findByRequestId(String requestId);

    /** 插入新工单，返回自增 id。重复 requestId 由适配器抛 DuplicateRequestException。 */
    Long insert(TicketRow row);

    /** 乐观锁 CAS：WHERE id=? AND version=?，返回影响行数。 */
    int updateWithVersion(Long id, int expectedVersion, TicketRow patch);

    /** 回收订单：清空处理人及派单/接单/完成时间（CAS 之后同事务调用，version 传新值）。 */
    int clearAssignment(Long id, int expectedVersion);

    /** 调整工程师当前负载（按 sys_user.id 定位 engineer 档案；delta 为 +1/-1，结果不小于 0）。 */
    void adjustEngineerLoad(Long engineerUserId, int delta);

    /** 按 sys_user.id 查工程师在岗/容量快照，用于派单前校验；找不到返回 null。 */
    EngineerSlot findEngineerSlot(Long engineerUserId);

    void insertStatusLog(Long ticketId, TicketStatus from, TicketStatus to,
                         TicketOperation operation, Long operatorId,
                         TicketRole role, String remark);

    void insertRecord(Long ticketId, TicketOperation operation, Long operatorId, String content);

    /** 采纳/驳回建议由 C 的 SuggestionService 完成，这里只流水。 */
    void writeLog(Long ticketId, String action, Long operatorId, String role, String remark);

    List<TicketOperation> listOperations(Long ticketId);

    /** 重复 requestId：适配器把唯一键冲突转成此异常，核心层回放首次结果。 */
    final class DuplicateRequestException extends RuntimeException {
        public DuplicateRequestException(String message) {
            super(message);
        }
    }

    /** 工程师在岗与负载快照。 */
    record EngineerSlot(Long engineerId, Integer capacity, Integer currentLoad, Integer onDuty) {
    }
}
