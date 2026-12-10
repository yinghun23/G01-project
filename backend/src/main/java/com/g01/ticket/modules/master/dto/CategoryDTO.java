package com.g01.ticket.modules.master.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "工单分类新增/修改")
public class CategoryDTO {

    @Schema(description = "分类编码", example = "AC")
    @NotBlank(message = "分类编码不能为空")
    @Size(min = 2, max = 30, message = "分类编码长度需在 2-30 之间")
    @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "分类编码需大写字母开头，只含大写字母、数字、下划线")
    private String code;

    @Schema(description = "分类名称", example = "空调制冷")
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称不能超过 50 个字符")
    private String name;

    @Schema(description = "默认处理组", example = "制冷组")
    @Size(max = 50, message = "默认处理组不能超过 50 个字符")
    private String defaultGroup;

    @Schema(description = "SLA 小时数", example = "24")
    @Min(value = 1, message = "SLA 不能小于 1 小时")
    @Max(value = 720, message = "SLA 不能超过 720 小时")
    private Integer slaHours;

    @Schema(description = "匹配关键词，逗号分隔", example = "空调,不制冷,漏水")
    @Size(max = 255, message = "关键词不能超过 255 个字符")
    private String keywords;

    @Schema(description = "排序号", example = "1")
    private Integer sortNo;

    @Schema(description = "是否启用：1 启用 0 停用", example = "1")
    private Integer enabled;
}
