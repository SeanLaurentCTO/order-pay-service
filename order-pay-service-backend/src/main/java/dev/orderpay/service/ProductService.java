package dev.orderpay.service;

import dev.orderpay.response.ProductResponse;

import java.util.List;

/** 商品查询。 */
public interface ProductService {

    /** 返回所有在售商品，按 id 排序。下架的商品不会出现在列表里。 */
    List<ProductResponse> listActive();
}