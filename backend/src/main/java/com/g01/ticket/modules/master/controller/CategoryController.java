package com.g01.ticket.modules.master.controller;

import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.master.dto.CategoryDTO;
import com.g01.ticket.modules.master.entity.TicketCategory;
import com.g01.ticket.modules.master.service.CategoryService;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "02-主数据-工单分类")
@Validated
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "分页查询分类", description = "所有登录用户可读，提交工单时需要选分类")
    @GetMapping
    public Result<PageResult<TicketCategory>> page(@Valid PageQuery query,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer enabled) {
        return Result.ok(categoryService.page(query, keyword, enabled));
    }

    @Operation(summary = "分类详情")
    @GetMapping("/{id}")
    public Result<TicketCategory> detail(@PathVariable Long id) {
        return Result.ok(categoryService.detail(id));
    }

    @Operation(summary = "新增分类", description = "仅调度员")
    @RequireRole(RoleCode.DISPATCHER)
    @PostMapping
    public Result<Void> create(@Valid @RequestBody CategoryDTO dto) {
        categoryService.create(dto);
        return Result.ok();
    }

    @Operation(summary = "修改分类", description = "仅调度员")
    @RequireRole(RoleCode.DISPATCHER)
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategoryDTO dto) {
        categoryService.update(id, dto);
        return Result.ok();
    }

    @Operation(summary = "删除分类", description = "仅调度员；被工单引用时数据库外键会拒绝删除")
    @RequireRole(RoleCode.DISPATCHER)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok();
    }
}
