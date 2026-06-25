package com.cm.user.service;

import com.cm.dto.UserLoginDTO;
import com.cm.entity.User;
import com.cm.vo.UserLoginVO;

public interface UserService {
    User wxLogin(UserLoginDTO userLoginDTO);

    String getUserNameById(Long id);
}
