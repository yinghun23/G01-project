package com.g01.ticket.modules.ai.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.ai.dto.DispatchContext;
import com.g01.ticket.modules.ai.dto.DispatchSuggestion;
import com.g01.ticket.modules.ai.dto.EngineerCandidateScore;
import com.g01.ticket.modules.ai.dto.SuggestPreviewDTO;
import com.g01.ticket.modules.ai.engine.CandidateScorer;
import com.g01.ticket.modules.ai.engine.DispatchAdvisor;
import com.g01.ticket.modules.ai.entity.AiSuggestion;
import com.g01.ticket.modules.ai.mapper.AiSuggestionMapper;
import com.g01.ticket.modules.ai.service.SuggestionService;
import com.g01.ticket.modules.ai.vo.SuggestionCandidateVO;
import com.g01.ticket.modules.ai.vo.SuggestionDetailVO;
import com.g01.ticket.modules.ai.vo.SuggestionPreviewVO;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.TicketCategory;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.master.mapper.TicketCategoryMapper;
import com.g01.ticket.modules.stats.mapper.StatsMapper;
import com.g01.ticket.modules.stats.vo.EngineerResponseStat;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.query.mapper.TicketQueryMapper;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuggestionServiceImpl implements SuggestionService {

    private static final BigDecimal ZERO_3 = new BigDecimal("0.000");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal LOW_CONFIDENCE_THRESHOLD = new BigDecimal("0.6");
    private static final int SCALE = 3;

    private final DispatchAdvisor dispatchAdvisor;
    private final CandidateScorer candidateScorer;
    private final TicketCategoryMapper ticketCategoryMapper;
    private final EngineerMapper engineerMapper;
    private final AiSuggestionMapper aiSuggestionMapper;
    private final TicketQueryMapper ticketQueryMapper;
    private final StatsMapper statsMapper;

    /**
     * B 的提交工单事务内调用（ticket 插入之后）。C 不自行开启事务；数据库写入异常向上抛出，
     * 计算异常在方法内降级为空建议。
     */
    @Override
    public AiSuggestion generateOnSubmit(Ticket ticket) {
        if (ticket == null || ticket.getId() == null) {
            throw new IllegalArgumentException("ticket and ticket.id must not be null");
        }
        AiSuggestion suggestion = new AiSuggestion();
        suggestion.setTicketId(ticket.getId());
        suggestion.setAdopted(0);
        suggestion.setRejectReason(null);
        suggestion.setCreatedAt(LocalDateTime.now());

        try {
            DispatchContext context = buildContext(ticket.getTitle(), ticket.getDescription());
            DispatchSuggestion result = dispatchAdvisor.suggest(context);
            suggestion.setSuggestedCategoryId(result.getSuggestedCategoryId());
            suggestion.setSuggestedEngineerId(result.getSuggestedEngineerId());
            suggestion.setConfidence(scale3(result.getConfidence()));
            suggestion.setReason(truncate(result.getReason(), 500));
        } catch (RuntimeException ex) {
            // 降级只针对计算/只读预取异常；下面的 insert 失败仍向上抛给 B 的事务。
            log.warn("建议引擎计算降级, ticketId={}", ticket.getId(), ex);
            suggestion.setSuggestedCategoryId(null);
            suggestion.setSuggestedEngineerId(null);
            suggestion.setConfidence(ZERO_3);
            suggestion.setReason(truncate(
                    "建议引擎降级：" + ex.getClass().getSimpleName() + "，请调度员人工派单", 500));
        }
        aiSuggestionMapper.insert(suggestion);
        return suggestion;
    }

    @Override
    public int markAdopted(Long ticketId) {
        AiSuggestion latest = findLatestSuggestion(ticketId);
        if (latest == null) {
            return 0;
        }
        if (latest.getSuggestedCategoryId() == null && latest.getSuggestedEngineerId() == null) {
            // 降级空建议不能走采纳分支，B 应走人工派单分支。
            return 0;
        }
        return aiSuggestionMapper.update(null, new LambdaUpdateWrapper<AiSuggestion>()
                .eq(AiSuggestion::getId, latest.getId())
                .set(AiSuggestion::getAdopted, 1));
    }

    @Override
    public int markRejected(Long ticketId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "驳回原因不能为空");
        }
        if (reason.length() > 255) {
            throw new BizException(ResultCode.PARAM_ERROR, "驳回原因长度不能超过255");
        }
        AiSuggestion latest = findLatestSuggestion(ticketId);
        if (latest == null) {
            return 0;
        }
        return aiSuggestionMapper.update(null, new LambdaUpdateWrapper<AiSuggestion>()
                .eq(AiSuggestion::getId, latest.getId())
                .set(AiSuggestion::getAdopted, 0)
                .set(AiSuggestion::getRejectReason, reason));
    }

    @Override
    public SuggestionPreviewVO preview(SuggestPreviewDTO dto) {
        requireAnyRole(RoleCode.REPORTER, RoleCode.DISPATCHER);
        try {
            DispatchContext context = buildContext(dto.getTitle(), dto.getDescription());
            DispatchSuggestion result = dispatchAdvisor.suggest(context);
            return toPreviewVO(result);
        } catch (BizException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("建议预览计算失败", ex);
            throw new BizException(ResultCode.SYSTEM_ERROR, "建议引擎暂时不可用，请稍后重试");
        }
    }

    @Override
    public SuggestionDetailVO getSuggestionDetail(Long ticketId) {
        requireAnyRole(RoleCode.DISPATCHER);
        if (ticketId == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "工单 id 不能为空");
        }
        Ticket ticket = ticketQueryMapper.selectById(ticketId);
        if (ticket == null) {
            throw new BizException(ResultCode.NOT_FOUND, "工单不存在");
        }

        AiSuggestion latest = findLatestSuggestion(ticketId);
        SuggestionDetailVO detail = new SuggestionDetailVO();
        detail.setTicketId(ticketId);
        detail.setCandidates(new ArrayList<>());
        if (latest == null) {
            return detail;
        }
        detail.setId(latest.getId());
        detail.setSuggestedCategoryId(latest.getSuggestedCategoryId());
        detail.setSuggestedEngineerId(latest.getSuggestedEngineerId());
        detail.setConfidence(latest.getConfidence() == null ? ZERO_3 : scale3(latest.getConfidence()));
        detail.setReason(latest.getReason());
        detail.setAdopted(latest.getAdopted());
        detail.setRejectReason(latest.getRejectReason());
        detail.setCreatedAt(latest.getCreatedAt());
        boolean empty = latest.getSuggestedCategoryId() == null && latest.getSuggestedEngineerId() == null;
        detail.setLowConfidence(!empty && detail.getConfidence().compareTo(LOW_CONFIDENCE_THRESHOLD) < 0);

        List<Engineer> engineers = loadAllEngineers();
        Map<Long, BigDecimal> responseMap = loadResponseMap();
        if (latest.getSuggestedCategoryId() != null) {
            TicketCategory category = ticketCategoryMapper.selectById(latest.getSuggestedCategoryId());
            if (category != null) {
                detail.setSuggestedCategoryName(category.getName());
                detail.setCandidates(toCandidateVOs(
                        candidateScorer.score(category.getCode(), engineers, responseMap)));
            }
        }
        if (latest.getSuggestedEngineerId() != null) {
            engineers.stream()
                    .filter(e -> latest.getSuggestedEngineerId().equals(e.getId()))
                    .findFirst()
                    .ifPresent(e -> detail.setSuggestedEngineerName(e.getName()));
        }
        return detail;
    }

    /**
     * 供 B 的人工派单/改派流程调用，返回某一分类下当前可派工程师与评分明细。
     * 不作为 C 的独立接口暴露（需求清单没有该接口）。
     */
    @Override
    public List<SuggestionCandidateVO> getCandidates(Long categoryId) {
        requireAnyRole(RoleCode.DISPATCHER);
        if (categoryId == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "分类 id 不能为空");
        }
        TicketCategory category = ticketCategoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BizException(ResultCode.NOT_FOUND, "分类不存在");
        }
        if (!Integer.valueOf(1).equals(category.getEnabled())) {
            throw new BizException(ResultCode.PARAM_ERROR, "分类已停用");
        }
        List<Engineer> engineers = loadAllEngineers();
        Map<Long, BigDecimal> responseMap = loadResponseMap();
        return toCandidateVOs(candidateScorer.score(category.getCode(), engineers, responseMap));
    }

    private AiSuggestion findLatestSuggestion(Long ticketId) {
        if (ticketId == null) {
            return null;
        }
        return aiSuggestionMapper.selectOne(new LambdaQueryWrapper<AiSuggestion>()
                .eq(AiSuggestion::getTicketId, ticketId)
                .orderByDesc(AiSuggestion::getId)
                .last("LIMIT 1"));
    }

    private DispatchContext buildContext(String title, String description) {
        List<TicketCategory> categories = ticketCategoryMapper.selectList(
                new LambdaQueryWrapper<TicketCategory>()
                        .eq(TicketCategory::getEnabled, 1)
                        .orderByAsc(TicketCategory::getSortNo)
                        .orderByAsc(TicketCategory::getId));
        List<Engineer> engineers = loadAllEngineers();
        Map<Long, BigDecimal> responseMap = loadResponseMap();
        return DispatchContext.builder()
                .title(title)
                .description(description)
                .categories(categories)
                .engineers(engineers)
                .responseMinutesByEngineerId(responseMap)
                .build();
    }

    private List<Engineer> loadAllEngineers() {
        return engineerMapper.selectList(new LambdaQueryWrapper<Engineer>()
                .orderByAsc(Engineer::getId));
    }

    private Map<Long, BigDecimal> loadResponseMap() {
        Map<Long, BigDecimal> result = new HashMap<>();
        List<EngineerResponseStat> stats = statsMapper.selectEngineerResponseStats();
        for (EngineerResponseStat stat : stats) {
            if (stat.getEngineerId() != null && stat.getAvgMinutes() != null) {
                result.put(stat.getEngineerId(), stat.getAvgMinutes());
            }
        }
        return result;
    }

    private SuggestionPreviewVO toPreviewVO(DispatchSuggestion result) {
        SuggestionPreviewVO vo = new SuggestionPreviewVO();
        vo.setSuggestedCategoryId(result.getSuggestedCategoryId());
        vo.setSuggestedCategoryName(result.getSuggestedCategoryName());
        vo.setCategoryScore(scale3(result.getCategoryScore()));
        vo.setMatchedKeywords(result.getMatchedKeywords() == null ? List.of() : result.getMatchedKeywords());
        vo.setSuggestedEngineerId(result.getSuggestedEngineerId());
        vo.setSuggestedEngineerName(result.getSuggestedEngineerName());
        vo.setEngineerScore(scale3(result.getEngineerScore()));
        vo.setConfidence(scale3(result.getConfidence()));
        vo.setLowConfidence(result.isLowConfidence());
        vo.setReason(result.getReason());
        vo.setCandidates(toCandidateVOs(result.getCandidates()));
        return vo;
    }

    private List<SuggestionCandidateVO> toCandidateVOs(List<EngineerCandidateScore> scores) {
        List<SuggestionCandidateVO> result = new ArrayList<>();
        if (scores == null) {
            return result;
        }
        for (EngineerCandidateScore score : scores) {
            SuggestionCandidateVO vo = new SuggestionCandidateVO();
            vo.setEngineerId(score.getEngineerId());
            vo.setUserId(score.getUserId());
            vo.setName(score.getName());
            vo.setSkills(score.getSkills());
            vo.setCapacity(score.getCapacity());
            vo.setCurrentLoad(score.getCurrentLoad());
            vo.setOnDuty(score.getOnDuty());
            vo.setSkillLevel(score.getSkillLevel());
            vo.setAssessmentScore(score.getAssessmentScoreRaw());
            vo.setSkillMatch(scale3(score.getSkillMatch()));
            vo.setIdleRate(scale3(score.getIdleRate()));
            vo.setHistoryScore(scale3(score.getHistoryScore()));
            vo.setResponseScore(scale3(score.getResponseScore()));
            vo.setEngineerScore(scale3(score.getEngineerScore()));
            result.add(vo);
        }
        return result;
    }

    private void requireAnyRole(RoleCode... roles) {
        LoginUser user = UserContext.getRequired();
        for (RoleCode role : roles) {
            if (role == user.getRole()) {
                return;
            }
        }
        throw new BizException(ResultCode.FORBIDDEN, "当前角色无权访问该接口");
    }

    private static BigDecimal scale3(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max - 1) + "…";
    }
}
