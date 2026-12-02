package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.entity.User;

import java.util.List;

public interface UserService {
    List<User> list();

    User getById(Long id);

    User getByUsername(String username);

    List<User> listByRole(String role);

    boolean save(User user);

    boolean updateById(User user);

    boolean removeById(Long id);
}
