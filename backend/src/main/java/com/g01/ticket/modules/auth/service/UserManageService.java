package com.g01.ticket.modules.auth.service;

import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.modules.auth.dto.PasswordChangeDTO;
import com.g01.ticket.modules.auth.dto.UserManageDTO;
import com.g01.ticket.modules.auth.dto.UserQueryDTO;
import com.g01.ticket.modules.auth.vo.UserManageVO;
import com.g01.ticket.security.LoginUser;

public interface UserManageService {

    PageResult<UserManageVO> list(UserQueryDTO query);

    /** 调度员修改账号状态/角色/重置密码，一次可提交多项，全部写留痕。 */
    void manage(Long userId, UserManageDTO dto, LoginUser operator);

    /** 本人修改密码。 */
    void changePassword(PasswordChangeDTO dto, LoginUser operator);
}
