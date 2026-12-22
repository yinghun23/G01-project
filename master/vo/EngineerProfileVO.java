package com.g01.ticket.modules.master.vo;

import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.EngineerAssessmentLog;
import lombok.Data;

import java.util.List;

/**
 * 工程师能力档案：本人只读视图，含历史评估留痕与工作量统计。
 */
@Data
public class EngineerProfileVO {

    private Engineer engineer;

    private List<EngineerAssessmentLog> assessments;

    /** 累计接单数 */
    private Long totalTickets;

    /** 已完成工单数 */
    private Long finishedTickets;

    /** 当前进行中工单数 */
    private Long processingTickets;
}
