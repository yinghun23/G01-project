package com.g01.ticket.modules.ticket.write.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 写操作返回结果（当前 Controller 统一返回 Void，此 VO 供需要详情的接口使用）。 */
@Data
@AllArgsConstructor
public class WriteResultVO {
    private Long ticketId;
    private String status;
    private int version;
    private boolean replayed;
}
