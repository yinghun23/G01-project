package com.g01.ticket.modules.ticket.write.core;

/** 写操作结果，核心层纯 Java 载体，适配层转成 A 的 Result<T>。 */
public final class TicketWriteResult {

    private final Long ticketId;
    private final TicketStatus status;
    private final int version;
    private final boolean replayed;

    public TicketWriteResult(Long ticketId, TicketStatus status, int version, boolean replayed) {
        this.ticketId = ticketId;
        this.status = status;
        this.version = version;
        this.replayed = replayed;
    }

    public static TicketWriteResult ok(Long ticketId, TicketStatus status, int version) {
        return new TicketWriteResult(ticketId, status, version, false);
    }

    public static TicketWriteResult replay(Long ticketId, TicketStatus status, int version) {
        return new TicketWriteResult(ticketId, status, version, true);
    }

    public Long getTicketId() { return ticketId; }
    public TicketStatus getStatus() { return status; }
    public int getVersion() { return version; }
    public boolean isReplayed() { return replayed; }
}
