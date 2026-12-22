package com.g01.ticket.modules.ai.controller;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.ai.dto.SuggestPreviewDTO;
import com.g01.ticket.modules.ai.service.SuggestionService;
import com.g01.ticket.modules.ai.vo.SuggestionDetailVO;
import com.g01.ticket.modules.ai.vo.SuggestionPreviewVO;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Validated
@RestController
@RequestMapping("/api")
@Tag(name = "06-分派建议", description = "建议预览、最新建议与候选工程师评分")
@RequiredArgsConstructor
public class SuggestionController {

    private final SuggestionService suggestionService;

    @PostMapping("/ai/suggest")
    @RequireRole({RoleCode.REPORTER, RoleCode.DISPATCHER})
    @Operation(summary = "建议预览", description = "只计算并返回，不落库；规则与提交工单时一致")
    public Result<SuggestionPreviewVO> preview(@Valid @RequestBody SuggestPreviewDTO dto) {
        return Result.ok(suggestionService.preview(dto));
    }

    @GetMapping("/tickets/{id}/suggestion")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "最新建议与候选评分", description = "返回工单最新一条 AI 建议及当前可派候选工程师评分明细")
    public Result<SuggestionDetailVO> detail(
            @Parameter(description = "工单 id", required = true) @PathVariable("id") Long id) {
        return Result.ok(suggestionService.getSuggestionDetail(id));
    }
}
