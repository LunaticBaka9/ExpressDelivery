package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.entity.Product;

import java.util.List;

public interface ProductService {
    List<Product> list();

    Product getById(Long id);

    List<Product> listByMerchantId(Long merchantId);

    List<Product> listByCategory(String category);

    boolean save(Product product);

    boolean updateById(Product product);

    boolean removeById(Long id);
}
