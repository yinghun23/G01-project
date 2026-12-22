package com.g01.ticket.modules.master.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.master.dto.AssessmentUpdateDTO;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.EngineerAssessmentLog;
import com.g01.ticket.modules.master.mapper.EngineerAssessmentLogMapper;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.master.service.EngineerAssessmentService;
import com.g01.ticket.modules.master.vo.EngineerProfileVO;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class EngineerAssessmentServiceImpl implements EngineerAssessmentService {

    private static final int MAX_HISTORY = 50;

    private final EngineerMapper engineerMapper;
    private final EngineerAssessmentLogMapper logMapper;

    @Override
    public EngineerProfileVO myProfile(Long userId) {
        Engineer engineer = findByUserId(userId);
        EngineerProfileVO vo = new EngineerProfileVO();
        vo.setEngineer(engineer);
        vo.setAssessments(recentLogs(engineer.getId()));
        vo.setTotalTickets(engineerMapper.countTotalTickets(userId));
        vo.setFinishedTickets(engineerMapper.countFinishedTickets(userId));
        vo.setProcessingTickets(engineerMapper.countProcessingTickets(userId));
        return vo;
    }

    @Override
    public List<EngineerAssessmentLog> assessments(Long engineerId, LoginUser operator) {
        Engineer engineer = requireEngineer(engineerId);
        if (operator.getRole() != RoleCode.DISPATCHER && !Objects.equals(engineer.getUserId(), operator.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN, "只能查看自己的能力评估记录");
        }
        return recentLogs(engineerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAssessment(Long engineerId, AssessmentUpdateDTO dto, LoginUser operator) {
        Engineer before = requireEngineer(engineerId);
        Engineer after = new Engineer();
        after.setId(engineerId);

        List<String> changes = new ArrayList<>();
        if (dto.getSkillLevel() != null && !Objects.equals(dto.getSkillLevel(), before.getSkillLevel())) {
            after.setSkillLevel(dto.getSkillLevel());
            changes.add("能力等级 " + before.getSkillLevel() + "→" + dto.getSkillLevel());
        }
        if (dto.getExperienceYears() != null && !Objects.equals(dto.getExperienceYears(), before.getExperienceYears())) {
            after.setExperienceYears(dto.getExperienceYears());
            changes.add("从业年限 " + before.getExperienceYears() + "→" + dto.getExperienceYears());
        }
        if (dto.getSkills() != null && !Objects.equals(dto.getSkills(), before.getSkills())) {
            after.setSkills(dto.getSkills());
            changes.add("技能 " + before.getSkills() + "→" + dto.getSkills());
        }
        if (dto.getAssessmentScore() != null && !Objects.equals(dto.getAssessmentScore().stripTrailingZeros(),
                before.getAssessmentScore() == null ? null : before.getAssessmentScore().stripTrailingZeros())) {
            after.setAssessmentScore(dto.getAssessmentScore());
            changes.add("评价分 " + fmt(before.getAssessmentScore()) + "→" + fmt(dto.getAssessmentScore()));
        }
        if (dto.getEvaluation() != null && !Objects.equals(dto.getEvaluation(), before.getEvaluation())) {
            after.setEvaluation(dto.getEvaluation());
            changes.add("评语已更新");
        }
        if (changes.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "没有检测到任何变更");
        }
        after.setAssessmentTime(LocalDateTime.now());
        engineerMapper.updateById(after);

        EngineerAssessmentLog record = new EngineerAssessmentLog();
        record.setEngineerId(engineerId);
        record.setOperatorId(operator.getUserId());
        record.setOperatorName(operator.getRealName() == null ? operator.getUsername() : operator.getRealName());
        record.setSkillLevelBefore(before.getSkillLevel());
        record.setSkillLevelAfter(after.getSkillLevel() == null ? before.getSkillLevel() : after.getSkillLevel());
        record.setAssessmentScoreBefore(before.getAssessmentScore());
        record.setAssessmentScoreAfter(after.getAssessmentScore() == null ? before.getAssessmentScore() : after.getAssessmentScore());
        record.setExperienceYearsBefore(before.getExperienceYears());
        record.setExperienceYearsAfter(after.getExperienceYears() == null ? before.getExperienceYears() : after.getExperienceYears());
        record.setSkillsBefore(before.getSkills());
        record.setSkillsAfter(after.getSkills() == null ? before.getSkills() : after.getSkills());
        record.setEvaluation(dto.getEvaluation() == null ? before.getEvaluation() : dto.getEvaluation());
        record.setChangeSummary(String.join("；", changes));
        record.setCreateTime(LocalDateTime.now());
        logMapper.insert(record);
        log.info("能力评估调整 engineerId={} operator={} changes={}", engineerId, operator.getUsername(), record.getChangeSummary());
    }

    private List<EngineerAssessmentLog> recentLogs(Long engineerId) {
        return logMapper.selectList(Wrappers.<EngineerAssessmentLog>lambdaQuery()
                .eq(EngineerAssessmentLog::getEngineerId, engineerId)
                .orderByDesc(EngineerAssessmentLog::getCreateTime)
                .orderByDesc(EngineerAssessmentLog::getId)
                .last("LIMIT " + MAX_HISTORY));
    }

    private Engineer requireEngineer(Long id) {
        Engineer engineer = engineerMapper.selectById(id);
        if (engineer == null) {
            throw new BizException(ResultCode.NOT_FOUND, "工程师不存在");
        }
        return engineer;
    }

    private Engineer findByUserId(Long userId) {
        Engineer engineer = engineerMapper.selectOne(Wrappers.<Engineer>lambdaQuery()
                .eq(Engineer::getUserId, userId).last("LIMIT 1"));
        if (engineer == null) {
            throw new BizException(ResultCode.NOT_FOUND, "当前账号未绑定工程师档案");
        }
        return engineer;
    }

    private static String fmt(BigDecimal value) {
        return value == null ? "—" : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
