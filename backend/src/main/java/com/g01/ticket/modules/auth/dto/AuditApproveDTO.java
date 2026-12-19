package com.g01.ticket.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 审核通过时可顺带指定工程师档案的班组与技能；留空则使用默认值。 */
@Data
@Schema(description = "审核通过请求（可选参数）")
public class AuditApproveDTO {

    @Schema(description = "所属班组", example = "制冷组")
    @Size(max = 50, message = "班组不能超过 50 个字符")
    private String groupName;

    @Schema(description = "技能编码，逗号分隔", example = "AC,ELEC")
    @Size(max = 255, message = "技能不能超过 255 个字符")
    private String skills;

    @Schema(description = "能力等级 JUNIOR/MIDDLE/SENIOR/EXPERT", example = "JUNIOR")
    @Size(max = 20, message = "能力等级不能超过 20 个字符")
    private String skillLevel;
}
