package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.User;

public interface UserService extends IService<User> {

    User getByUsername(String username);
}
