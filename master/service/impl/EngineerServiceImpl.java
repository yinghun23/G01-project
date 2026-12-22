package com.g01.ticket.modules.master.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.master.service.EngineerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class EngineerServiceImpl extends ServiceImpl<EngineerMapper, Engineer>
        implements EngineerService {

    @Override
    public PageResult<Engineer> page(PageQuery query, String keyword, Integer onDuty) {
        IPage<Engineer> page = page(query.toPage(), Wrappers.<Engineer>lambdaQuery()
                .eq(onDuty != null, Engineer::getOnDuty, onDuty)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(Engineer::getName, keyword)
                        .or()
                        .like(Engineer::getSkills, keyword)
                        .or()
                        .like(Engineer::getGroupName, keyword))
                .orderByDesc(Engineer::getOnDuty)
                .orderByAsc(Engineer::getCurrentLoad)
                .orderByAsc(Engineer::getId));
        return PageResult.of(page);
    }

    @Override
    public Engineer detail(Long id) {
        Engineer engineer = getById(id);
        if (engineer == null) {
            throw new BizException(ResultCode.NOT_FOUND, "工程师不存在");
        }
        return engineer;
    }

    @Override
    public void updateDuty(Long id, Integer onDuty) {
        if (onDuty == null || (onDuty != 0 && onDuty != 1)) {
            throw new BizException(ResultCode.PARAM_ERROR, "在岗状态只能是 0 或 1");
        }
        Engineer engineer = detail(id);
        engineer.setOnDuty(onDuty);
        updateById(engineer);
        log.info("工程师 id={} 在岗状态改为 {}", id, onDuty);
    }

    @Override
    public void updateCapacity(Long id, Integer capacity) {
        if (capacity == null || capacity < 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "容量不能小于 1");
        }
        Engineer engineer = detail(id);
        int load = engineer.getCurrentLoad() == null ? 0 : engineer.getCurrentLoad();
        if (capacity < load) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "容量不能小于当前负载（" + load + "）");
        }
        engineer.setCapacity(capacity);
        updateById(engineer);
    }
}
