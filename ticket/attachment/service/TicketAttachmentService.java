package com.g01.ticket.modules.ticket.attachment.service;

import com.g01.ticket.modules.ticket.attachment.entity.TicketAttachment;
import com.g01.ticket.security.LoginUser;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface TicketAttachmentService {

    List<TicketAttachment> list(Long ticketId, LoginUser user);

    TicketAttachment upload(Long ticketId, MultipartFile file, LoginUser user);

    /** 附件归属校验后的单条记录，供下载使用。 */
    TicketAttachment get(Long ticketId, Long attachmentId, LoginUser user);

    byte[] load(TicketAttachment attachment);

    void delete(Long ticketId, Long attachmentId, LoginUser user);
}
