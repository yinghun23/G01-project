package com.g01.ticket.modules.master.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.modules.master.dto.CategoryDTO;
import com.g01.ticket.modules.master.entity.TicketCategory;

public interface CategoryService extends IService<TicketCategory> {

    PageResult<TicketCategory> page(PageQuery query, String keyword, Integer enabled);

    TicketCategory detail(Long id);

    void create(CategoryDTO dto);

    void update(Long id, CategoryDTO dto);

    void delete(Long id);
}
