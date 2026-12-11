package dev.orderpay.service.impl;

import dev.orderpay.dao.ProductRepository;
import dev.orderpay.response.ProductResponse;
import dev.orderpay.service.ProductService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository products;

    ProductServiceImpl(ProductRepository products) {
        this.products = products;
    }

    /**
     * 查询当前 状态为 ACTIVE 的商品列表
     * */
    @Override
    public List<ProductResponse> listActive() {
        return products.findAllByActiveTrueOrderByIdAsc().stream()
                .map(ProductResponse::from)
                .toList();
    }
}
