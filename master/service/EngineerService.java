package com.g01.ticket.modules.master.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.modules.master.entity.Engineer;

public interface EngineerService extends IService<Engineer> {

    PageResult<Engineer> page(PageQuery query, String keyword, Integer onDuty);

    Engineer detail(Long id);

    void updateDuty(Long id, Integer onDuty);

    void updateCapacity(Long id, Integer capacity);
}
