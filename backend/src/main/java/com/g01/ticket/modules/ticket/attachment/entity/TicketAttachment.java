package com.g01.ticket.modules.ticket.attachment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 工单附件：磁盘存 UUID 文件名，表里保留原始文件名与上传人。 */
@Data
@TableName("ticket_attachment")
public class TicketAttachment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ticketId;

    private String fileName;

    private String storedName;

    private String contentType;

    private Long fileSize;

    private Long uploaderId;

    /** 由 Service 显式赋值（自动填充器只处理 createTime/updateTime，不覆盖 uploadTime） */
    private LocalDateTime uploadTime;
}
