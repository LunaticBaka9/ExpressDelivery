package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.mapper.MerchantMapper;
import com.lunaticbaka.backend.service.MerchantService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MerchantServiceImpl implements MerchantService {

    private final MerchantMapper merchantMapper;

    @Override
    public List<Merchant> list() {
        return merchantMapper.selectList(null);
    }

    @Override
    public Merchant getById(Long id) {
        return merchantMapper.selectById(id);
    }

    @Override
    public List<Merchant> listByCenterId(Long centerId) {
        return merchantMapper.selectList(new LambdaQueryWrapper<Merchant>().eq(Merchant::getCenterId, centerId));
    }

    @Override
    public boolean save(Merchant merchant) {
        return merchantMapper.insert(merchant) > 0;
    }

    @Override
    public boolean updateById(Merchant merchant) {
        return merchantMapper.updateById(merchant) > 0;
    }

    @Override
    public boolean removeById(Long id) {
        return merchantMapper.deleteById(id) > 0;
    }
}
