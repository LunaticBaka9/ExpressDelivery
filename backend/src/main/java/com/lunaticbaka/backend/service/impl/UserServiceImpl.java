package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.mapper.UserMapper;
import com.lunaticbaka.backend.service.UserService;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final JsonFileStorageService fileStorageService;

    @Override
    public List<User> list() {
        return userMapper.selectList(null);
    }

    @Override
    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    @Override
    public User getByUsername(String username) {
        return userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
    }

    @Override
    public List<User> listByRole(String role) {
        return userMapper.selectList(new LambdaQueryWrapper<User>().eq(User::getRole, role));
    }

    @Override
    public boolean save(User user) {
        boolean ok = userMapper.insert(user) > 0;
        if (ok) {
            fileStorageService.saveUsers(list());
        }
        return ok;
    }

    @Override
    public boolean updateById(User user) {
        boolean ok = userMapper.updateById(user) > 0;
        if (ok) {
            fileStorageService.saveUsers(list());
        }
        return ok;
    }

    @Override
    public boolean removeById(Long id) {
        boolean ok = userMapper.deleteById(id) > 0;
        if (ok) {
            fileStorageService.saveUsers(list());
        }
        return ok;
    }
}
