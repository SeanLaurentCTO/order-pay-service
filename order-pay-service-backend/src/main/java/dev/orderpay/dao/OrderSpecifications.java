package dev.orderpay.dao;

import dev.orderpay.entity.order.Order;
import dev.orderpay.request.AdminOrderFilter;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * 订单的动态查询条件。
 *
 * <p>管理员的筛选条件都是可选的：传了哪个就加哪个。如果用方法名派生查询，
 * 4 个可选条件就有 16 种组合，每种都要写一个方法；Specification 可以在运行时按需拼接。
 *
 * <p>root.get("status") 里写的是实体的属性名，不是数据库列名，和 JPQL 一样。
 */
public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    /**
     * 把筛选条件转换成 WHERE 子句，例如只传了 status 和 from：
     * WHERE status = ? AND created_at >= ?
     * 一个条件都没传时，没有 WHERE，查询全部订单。
     */
    public static Specification<Order> matching(AdminOrderFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.status() != null) {
                predicates.add(cb.equal(root.get("status"), filter.status()));
            }
            if (filter.userId() != null) {
                predicates.add(cb.equal(root.get("userId"), filter.userId()));
            }
            if (filter.orderNo() != null) {
                predicates.add(cb.equal(root.get("orderNo"), filter.orderNo()));  // 精确匹配，能用唯一索引
            }
            if (filter.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.from()));  // 左闭
            }
            if (filter.to() != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), filter.to()));                // 右开
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
