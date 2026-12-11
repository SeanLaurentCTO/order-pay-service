package dev.orderpay.dao;

import dev.orderpay.entity.order.Order;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 订单数据访问。保存订单时，明细会因为 cascade 自动一起保存，所以不需要单独的 OrderItemRepository。
 *
 * <p>分页和按用户查询的方法，到第 6 步写列表接口时再加。
 */
public interface OrderRepository extends JpaRepository<Order, Long> {
}
