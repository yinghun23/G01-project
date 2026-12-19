package com.g01.ticket.modules.master.service;

import com.g01.ticket.modules.master.dto.AssessmentUpdateDTO;
import com.g01.ticket.modules.master.entity.EngineerAssessmentLog;
import com.g01.ticket.modules.master.vo.EngineerProfileVO;
import com.g01.ticket.security.LoginUser;

import java.util.List;

public interface EngineerAssessmentService {

    /** 工程师查看自己的能力档案（含评估留痕与工作量统计） */
    EngineerProfileVO myProfile(Long userId);

    /** 评估历史：调度员可看全部，工程师仅能看自己 */
    List<EngineerAssessmentLog> assessments(Long engineerId, LoginUser operator);

    /** 调度员调整能力与评价，并写留痕 */
    void updateAssessment(Long engineerId, AssessmentUpdateDTO dto, LoginUser operator);
}
