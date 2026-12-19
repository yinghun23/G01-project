package com.g01.ticket.modules.ticket.attachment.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.ticket.attachment.entity.TicketAttachment;
import com.g01.ticket.modules.ticket.attachment.mapper.TicketAttachmentMapper;
import com.g01.ticket.modules.ticket.attachment.service.TicketAttachmentService;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.write.mapper.TicketWriteMapper;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketAttachmentServiceImpl implements TicketAttachmentService {

    private static final long MAX_SIZE = 10L * 1024 * 1024;

    private final TicketAttachmentMapper attachmentMapper;
    private final TicketWriteMapper ticketMapper;

    @Value("${g01.upload.dir:./uploads}")
    private String uploadDir;

    @Override
    public List<TicketAttachment> list(Long ticketId, LoginUser user) {
        requireAccessible(ticketId, user);
        return attachmentMapper.selectList(Wrappers.<TicketAttachment>lambdaQuery()
                .eq(TicketAttachment::getTicketId, ticketId)
                .orderByDesc(TicketAttachment::getUploadTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketAttachment upload(Long ticketId, MultipartFile file, LoginUser user) {
        requireAccessible(ticketId, user);
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ResultCode.PARAM_ERROR, "单个文件不能超过 10MB");
        }
        String original = sanitize(file.getOriginalFilename());
        String stored = UUID.randomUUID().toString().replace("-", "") + suffix(original);
        try {
            Path dir = dir();
            Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "附件保存失败，请稍后重试");
        }

        TicketAttachment att = new TicketAttachment();
        att.setTicketId(ticketId);
        att.setFileName(original);
        att.setStoredName(stored);
        att.setContentType(file.getContentType());
        att.setFileSize(file.getSize());
        att.setUploaderId(user.getUserId());
        att.setUploadTime(java.time.LocalDateTime.now());
        attachmentMapper.insert(att);
        return att;
    }

    @Override
    public TicketAttachment get(Long ticketId, Long attachmentId, LoginUser user) {
        requireAccessible(ticketId, user);
        TicketAttachment att = attachmentMapper.selectById(attachmentId);
        if (att == null || !ticketId.equals(att.getTicketId())) {
            throw new BizException(ResultCode.NOT_FOUND, "附件不存在");
        }
        return att;
    }

    @Override
    public byte[] load(TicketAttachment attachment) {
        try {
            return Files.readAllBytes(dir().resolve(attachment.getStoredName()));
        } catch (IOException e) {
            throw new BizException(ResultCode.NOT_FOUND, "附件文件已不存在");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long ticketId, Long attachmentId, LoginUser user) {
        TicketAttachment att = get(ticketId, attachmentId, user);
        if (!user.getUserId().equals(att.getUploaderId()) && user.getRole() != RoleCode.DISPATCHER) {
            throw new BizException(ResultCode.FORBIDDEN, "只有上传者或调度员可以删除附件");
        }
        attachmentMapper.deleteById(attachmentId);
        try {
            Files.deleteIfExists(dir().resolve(att.getStoredName()));
        } catch (IOException ignored) {
            // 记录已删除，磁盘残留不影响功能
        }
    }

    /** 附件属于工单详情的一部分：只有归属人（提交人/处理工程师）与调度员可访问。 */
    private void requireAccessible(Long ticketId, LoginUser user) {
        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new BizException(ResultCode.NOT_FOUND, "工单不存在");
        }
        boolean owner = user.getUserId().equals(ticket.getReporterId())
                || (ticket.getAssigneeId() != null && user.getUserId().equals(ticket.getAssigneeId()))
                || user.getRole() == RoleCode.DISPATCHER;
        if (!owner) {
            throw new BizException(ResultCode.FORBIDDEN, "无权访问该工单的附件");
        }
    }

    private Path dir() throws IOException {
        Path p = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(p);
        return p;
    }

    private static String sanitize(String name) {
        if (name == null || name.isBlank()) return "attachment";
        String base = Paths.get(name).getFileName().toString().replaceAll("[\\\\/:*?\"<>|]", "_");
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    private static String suffix(String name) {
        int i = name.lastIndexOf('.');
        return i > 0 && i < name.length() - 1 ? name.substring(i) : "";
    }
}
