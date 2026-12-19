package com.g01.ticket.modules.ticket.write.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** 内存实现，仅用于本机零依赖验证。 */
public class InMemoryTicketWriteStore implements TicketWriteStore {

    private final Map<Long, TicketRow> tickets = new ConcurrentHashMap<>();
    private final Map<String, Long> byRequestId = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(0);
    private final List<String> statusLogs = Collections.synchronizedList(new ArrayList<>());
    private final List<String> records = Collections.synchronizedList(new ArrayList<>());
    private final List<String> loadAdjustments = Collections.synchronizedList(new ArrayList<>());
    private final Map<Long, EngineerSlot> engineerSlots = new ConcurrentHashMap<>();

    public InMemoryTicketWriteStore() {
        // 测试默认：userId=5 的工程师在岗、容量 5、负载 1
        engineerSlots.put(5L, new EngineerSlot(5L, 5, 1, 1));
    }

    /** 模拟「读出旧版本后另一事务抢先更新」的时序。 */
    private Long nextBumpId;

    @Override
    public TicketRow findById(Long ticketId) {
        return tickets.get(ticketId);
    }

    @Override
    public TicketRow findByRequestId(String requestId) {
        Long id = byRequestId.get(requestId);
        return id == null ? null : tickets.get(id);
    }

    @Override
    public Long insert(TicketRow row) {
        if (byRequestId.containsKey(row.getRequestId())) {
            throw new DuplicateRequestException("重复 requestId：" + row.getRequestId());
        }
        long id = seq.incrementAndGet();
        row.setId(id);
        tickets.put(id, row);
        byRequestId.put(row.getRequestId(), id);
        return id;
    }

    @Override
    public int updateWithVersion(Long id, int expectedVersion, TicketRow patch) {
        if (Long.valueOf(id).equals(nextBumpId)) {
            TicketRow cur = tickets.get(id);
            cur.setVersion(cur.getVersion() + 1);   // 模拟并发抢先
            nextBumpId = null;
        }
        TicketRow stored = tickets.get(id);
        if (stored == null || stored.getVersion() != expectedVersion) {
            return 0;
        }
        if (patch.getStatus() != null) stored.setStatus(patch.getStatus());
        if (patch.getAssigneeId() != null) stored.setAssigneeId(patch.getAssigneeId());
        if (patch.getAssignTime() != null) stored.setAssignTime(patch.getAssignTime());
        if (patch.getAcceptTime() != null) stored.setAcceptTime(patch.getAcceptTime());
        if (patch.getFinishTime() != null) stored.setFinishTime(patch.getFinishTime());
        if (patch.getCloseTime() != null) stored.setCloseTime(patch.getCloseTime());
        if (patch.getReworkCount() != null) stored.setReworkCount(patch.getReworkCount());
        stored.setVersion(stored.getVersion() + 1);
        return 1;
    }

    @Override
    public int clearAssignment(Long id, int expectedVersion) {
        TicketRow stored = tickets.get(id);
        if (stored == null || stored.getVersion() != expectedVersion) {
            return 0;
        }
        stored.setAssigneeId(null);
        stored.setAssignTime(null);
        stored.setAcceptTime(null);
        stored.setFinishTime(null);
        return 1;
    }

    @Override
    public void adjustEngineerLoad(Long engineerUserId, int delta) {
        loadAdjustments.add(engineerUserId + ":" + delta);
        EngineerSlot s = engineerSlots.get(engineerUserId);
        if (s != null) {
            int load = Math.max(0, (s.currentLoad() == null ? 0 : s.currentLoad()) + delta);
            engineerSlots.put(engineerUserId,
                    new EngineerSlot(s.engineerId(), s.capacity(), load, s.onDuty()));
        }
    }

    @Override
    public EngineerSlot findEngineerSlot(Long engineerUserId) {
        return engineerUserId == null ? null : engineerSlots.get(engineerUserId);
    }

    public void putEngineerSlot(Long userId, int capacity, int currentLoad, int onDuty) {
        engineerSlots.put(userId, new EngineerSlot(userId, capacity, currentLoad, onDuty));
    }

    @Override
    public void insertStatusLog(Long ticketId, TicketStatus from, TicketStatus to,
                                TicketOperation operation, Long operatorId,
                                TicketRole role, String remark) {
        statusLogs.add(ticketId + "|" + from + "|" + to + "|" + operation + "|" + role + "|" + remark);
    }

    @Override
    public void insertRecord(Long ticketId, TicketOperation operation, Long operatorId, String content) {
        records.add(ticketId + "|" + operation + "|" + operatorId + "|" + content);
    }

    @Override
    public void writeLog(Long ticketId, String action, Long operatorId, String role, String remark) {
        statusLogs.add(ticketId + "|" + action + "|" + role + "|" + remark);
    }

    @Override
    public List<TicketOperation> listOperations(Long ticketId) {
        return List.of();
    }

    public List<String> getStatusLogs() {
        return statusLogs;
    }

    public List<String> getRecords() {
        return records;
    }

    public List<String> getLoadAdjustments() {
        return loadAdjustments;
    }

    public void scheduleBump(Long ticketId) {
        this.nextBumpId = ticketId;
    }
}
