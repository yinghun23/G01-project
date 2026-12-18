package com.g01.ticket.modules.master.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.master.dto.CategoryDTO;
import com.g01.ticket.modules.master.entity.TicketCategory;
import com.g01.ticket.modules.master.mapper.TicketCategoryMapper;
import com.g01.ticket.modules.master.service.CategoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class CategoryServiceImpl extends ServiceImpl<TicketCategoryMapper, TicketCategory>
        implements CategoryService {

    @Override
    public PageResult<TicketCategory> page(PageQuery query, String keyword, Integer enabled) {
        IPage<TicketCategory> page = page(query.toPage(), Wrappers.<TicketCategory>lambdaQuery()
                .eq(enabled != null, TicketCategory::getEnabled, enabled)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(TicketCategory::getName, keyword)
                        .or()
                        .like(TicketCategory::getCode, keyword))
                .orderByAsc(TicketCategory::getSortNo)
                .orderByAsc(TicketCategory::getId));
        return PageResult.of(page);
    }

    @Override
    public TicketCategory detail(Long id) {
        TicketCategory category = getById(id);
        if (category == null) {
            throw new BizException(ResultCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    @Override
    public void create(CategoryDTO dto) {
        checkCodeUnique(dto.getCode(), null);
        TicketCategory category = new TicketCategory();
        copy(dto, category);
        save(category);
        log.info("新增工单分类 code={}", dto.getCode());
    }

    @Override
    public void update(Long id, CategoryDTO dto) {
        TicketCategory exists = detail(id);
        checkCodeUnique(dto.getCode(), id);
        copy(dto, exists);
        updateById(exists);
    }

    @Override
    public void delete(Long id) {
        detail(id);
        try {
            removeById(id);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // 分类被工单引用时数据库外键会拒绝，转为可读的业务错误
            throw new BizException(ResultCode.PARAM_ERROR, "该分类已被工单引用，无法删除");
        }
        log.warn("删除工单分类 id={}", id);
    }

    private void checkCodeUnique(String code, Long excludeId) {
        Long count = baseMapper.selectCount(Wrappers.<TicketCategory>lambdaQuery()
                .eq(TicketCategory::getCode, code)
                .ne(excludeId != null, TicketCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "分类编码已存在");
        }
    }

    private void copy(CategoryDTO dto, TicketCategory target) {
        target.setCode(dto.getCode());
        target.setName(dto.getName());
        target.setDefaultGroup(dto.getDefaultGroup());
        target.setSlaHours(dto.getSlaHours() == null ? 24 : dto.getSlaHours());
        target.setKeywords(dto.getKeywords() == null ? "" : dto.getKeywords());
        target.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        target.setEnabled(dto.getEnabled() == null ? 1 : dto.getEnabled());
    }
}
