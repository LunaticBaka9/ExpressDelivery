package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.mapper.ProductMapper;
import com.lunaticbaka.backend.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductMapper productMapper;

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
        return productMapper.insert(product) > 0;
    }

    @Override
    public boolean updateById(Product product) {
        return productMapper.updateById(product) > 0;
    }

    @Override
    public boolean removeById(Long id) {
        return productMapper.deleteById(id) > 0;
    }
}
