package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.mapper.ProductMapper;
import com.lunaticbaka.backend.service.ProductService;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductMapper productMapper;
    private final JsonFileStorageService fileStorageService;

    @Override
    public List<Product> list() {
        return productMapper.selectList(null);
    }

    @Override
    public Product getById(Long id) {
        return productMapper.selectById(id);
    }

    @Override
    public List<Product> listByMerchantId(Long merchantId) {
        return productMapper.selectList(new LambdaQueryWrapper<Product>().eq(Product::getMerchantId, merchantId));
    }

    @Override
    public List<Product> listByCategory(String category) {
        return productMapper.selectList(new LambdaQueryWrapper<Product>().eq(Product::getCategory, category));
    }

    @Override
    public boolean save(Product product) {
        boolean ok = productMapper.insert(product) > 0;
        if (ok) {
            fileStorageService.saveProducts(list());
        }
        return ok;
    }

    @Override
    public boolean updateById(Product product) {
        boolean ok = productMapper.updateById(product) > 0;
        if (ok) {
            fileStorageService.saveProducts(list());
        }
        return ok;
    }

    @Override
    public boolean removeById(Long id) {
        boolean ok = productMapper.deleteById(id) > 0;
        if (ok) {
            fileStorageService.saveProducts(list());
        }
        return ok;
    }
}
