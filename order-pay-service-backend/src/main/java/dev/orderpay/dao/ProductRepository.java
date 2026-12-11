package dev.orderpay.dao;

import dev.orderpay.entity.product.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** 商品数据访问。Spring Data JPA 会根据方法名自动生成 SQL，不需要手写实现。 */
public interface ProductRepository extends JpaRepository<Product, Long> {

    /** 在售商品，按 id 排序。生成的 SQL：WHERE active = true ORDER BY id ASC */
    List<Product> findAllByActiveTrueOrderByIdAsc();
}
