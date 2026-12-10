package com.g01.ticket.common.page;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 统一分页入参。
 * 使用方式：Controller 方法参数上加 {@code @Validated}，即可让 @Min/@Max 生效。
 */
@Data
public class PageQuery {

    @Min(value = 1, message = "页码不能小于 1")
    private long pageNum = 1;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private long pageSize = 10;

    public <T> IPage<T> toPage() {
        return new Page<>(pageNum, pageSize);
    }
}
