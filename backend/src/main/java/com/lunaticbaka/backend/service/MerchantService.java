package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.entity.Merchant;

import java.util.List;

public interface MerchantService {
    List<Merchant> list();

    Merchant getById(Long id);

    List<Merchant> listByCenterId(Long centerId);

    boolean save(Merchant merchant);

    boolean updateById(Merchant merchant);

    boolean removeById(Long id);
}
