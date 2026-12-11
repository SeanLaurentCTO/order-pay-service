package dev.orderpay.controller;

import dev.orderpay.response.ProductResponse;
import dev.orderpay.service.ProductService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商品接口。GET /api/products 在 SecurityConfig 中配置为 permitAll，不需要登录。
 * @SecurityRequirements 让 Swagger 不在这个接口上显示锁图标。
 */
@RestController
@RequestMapping("/api/products")
@SecurityRequirements
class ProductController {

    private final ProductService productService;

    ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** 在售商品列表。 */
    @GetMapping
    List<ProductResponse> list() {
        return productService.listActive();
    }
}