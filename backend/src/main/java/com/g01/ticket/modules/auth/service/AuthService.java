package com.g01.ticket.modules.auth.service;

import com.g01.ticket.modules.auth.dto.LoginDTO;
import com.g01.ticket.modules.auth.dto.RegisterDTO;
import com.g01.ticket.modules.auth.vo.LoginVO;
import com.g01.ticket.modules.auth.vo.UserInfoVO;

public interface AuthService {

    /** 注册：用户名唯一，密码 BCrypt 入库，默认角色为提交人 */
    void register(RegisterDTO dto);

    /** 登录：校验密码，签发 JWT */
    LoginVO login(LoginDTO dto);

    /** 当前登录用户信息 */
    UserInfoVO currentUser();

    /** 登出：JWT 无状态，服务端只记录日志，由前端丢弃 Token */
    void logout();
}
