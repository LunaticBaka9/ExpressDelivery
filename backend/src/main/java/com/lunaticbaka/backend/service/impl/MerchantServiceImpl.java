package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.mapper.MerchantMapper;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MerchantServiceImpl implements MerchantService {

    private final MerchantMapper merchantMapper;
    private final JsonFileStorageService fileStorageService;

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
        boolean ok = merchantMapper.insert(merchant) > 0;
        if (ok) {
            fileStorageService.saveMerchants(list());
        }
        return ok;
    }

    @Override
    public boolean updateById(Merchant merchant) {
        boolean ok = merchantMapper.updateById(merchant) > 0;
        if (ok) {
            fileStorageService.saveMerchants(list());
        }
        return ok;
    }

    @Override
    public boolean removeById(Long id) {
        boolean ok = merchantMapper.deleteById(id) > 0;
        if (ok) {
            fileStorageService.saveMerchants(list());
        }
        return ok;
    }
}
