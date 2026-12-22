package com.g01.ticket.security;

import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import org.springframework.stereotype.Component;

/**
 * 数据归属校验：防水平越权。
 * <p>约定在 Service 层调用，Controller 只是入口，不能作为唯一防线。</p>
 */
@Component
public class DataOwnerChecker {

    /**
     * 校验当前用户是否是这条数据的所有者；调度员豁免。
     *
     * @param ownerId 数据所属用户 id
     * @param action  动作描述，用于拼错误信息，如"查看该工单"
     */
    public void checkOwner(Long ownerId, String action) {
        LoginUser current = UserContext.getRequired();
        if (isDispatcher()) {
            return;
        }
        if (ownerId == null || !ownerId.equals(current.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权" + action);
        }
    }

    /**
     * 校验当前用户就是本人（如"只能看自己的工单列表"）。
     */
    public void checkSelf(Long userId, String action) {
        LoginUser current = UserContext.getRequired();
        if (userId == null || !userId.equals(current.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权" + action);
        }
    }

    public boolean isDispatcher() {
        return UserContext.getRole() == RoleCode.DISPATCHER;
    }

    public boolean isEngineer() {
        return UserContext.getRole() == RoleCode.ENGINEER;
    }

    public boolean isReporter() {
        return UserContext.getRole() == RoleCode.REPORTER;
    }
}
