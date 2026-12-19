package com.g01.ticket.modules.ticket.attachment.controller;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.ticket.attachment.entity.TicketAttachment;
import com.g01.ticket.modules.ticket.attachment.service.TicketAttachmentService;
import com.g01.ticket.security.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "09-工单附件", description = "报修图片/文件上传、列表、下载与删除")
@RestController
@RequestMapping("/api/tickets/{ticketId}/attachments")
@RequiredArgsConstructor
public class TicketAttachmentController {

    private final TicketAttachmentService attachmentService;

    @Operation(summary = "附件列表", description = "仅归属人与调度员可查看")
    @GetMapping
    public Result<List<TicketAttachment>> list(@PathVariable Long ticketId) {
        return Result.ok(attachmentService.list(ticketId, UserContext.getRequired()));
    }

    @Operation(summary = "上传附件", description = "multipart/form-data，字段名 file，单文件最大 10MB")
    @PostMapping
    public Result<TicketAttachment> upload(@PathVariable Long ticketId,
                                           @RequestParam("file") MultipartFile file) {
        return Result.ok(attachmentService.upload(ticketId, file, UserContext.getRequired()));
    }

    @Operation(summary = "下载/预览附件")
    @GetMapping("/{attachmentId}")
    public ResponseEntity<byte[]> download(@PathVariable Long ticketId,
                                           @PathVariable Long attachmentId) {
        TicketAttachment att = attachmentService.get(ticketId, attachmentId, UserContext.getRequired());
        String type = att.getContentType() == null ? "application/octet-stream" : att.getContentType();
        String encoded = URLEncoder.encode(att.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + encoded)
                .body(attachmentService.load(att));
    }

    @Operation(summary = "删除附件", description = "上传者本人或调度员")
    @DeleteMapping("/{attachmentId}")
    public Result<Void> delete(@PathVariable Long ticketId, @PathVariable Long attachmentId) {
        attachmentService.delete(ticketId, attachmentId, UserContext.getRequired());
        return Result.ok();
    }
}
