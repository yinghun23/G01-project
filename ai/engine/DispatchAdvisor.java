package com.g01.ticket.modules.ai.engine;

import com.g01.ticket.modules.ai.dto.DispatchContext;
import com.g01.ticket.modules.ai.dto.DispatchSuggestion;

/**
 * 建议引擎抽象。本地规则实现为 RuleDispatchAdvisor；未来接入外部模型时只替换实现类。
 */
public interface DispatchAdvisor {

    DispatchSuggestion suggest(DispatchContext context);
}
