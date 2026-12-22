package dev.orderpay.dao;

import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 订单数据访问。保存订单时，明细会因为 cascade 自动一起保存，所以不需要单独的 OrderItemRepository。
 *
 * 修改成分页查询的返回逻辑
 *
 * <p>下面的方法都由 Spring Data 根据方法名自动生成 SQL，不需要手写实现。
 *
 * <p>JpaSpecificationExecutor：提供 findAll(Specification, Pageable)，
 * 用于管理员按可选条件动态查询（见 OrderSpecifications）。
 */
public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    /**
     * 查询某个用户的某个订单：WHERE id = ? AND user_id = ?
     *
     * <p>把归属写进查询条件，别人的订单和不存在的订单都查不到，返回结果一样（都会变成 404）。
     */
    Optional<Order> findByIdAndUserId(Long id, Long userId);

    /**
     * 某个用户的订单，分页：WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?
     *
     * <p>排序写在方法名里，固定不变，正好对应索引 idx_orders_user_created (user_id, created_at, id)。
     * 返回 Page 时，Spring Data 还会额外执行一条 COUNT 查询，用来计算总条数和总页数。
     */
    Page<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    /** 同上，再加一个状态条件：WHERE user_id = ? AND status = ? ... */
    Page<Order> findByUserIdAndStatusOrderByCreatedAtDescIdDesc(Long userId, OrderStatus status, Pageable pageable);

    /** 管理员查看用户详情时的订单统计：SELECT COUNT(*) ... WHERE user_id = ?（走 idx_orders_user_created） */
    long countByUserId(Long userId);

    /** 同上，再加状态条件 */
    long countByUserIdAndStatus(Long userId, OrderStatus status);

    /**
     * 查询并锁住订单：SELECT ... FROM orders WHERE id = ? AND user_id = ? FOR UPDATE
     *
     * <p>@Lock(PESSIMISTIC_WRITE) 会在 SQL 末尾加上 FOR UPDATE。其他事务要锁同一行时，
     * 必须等当前事务提交。用于创建支付：同一订单的并发请求会排队，不会各建一条支付记录。
     * 方法名里的 WithLock 只是给人看的，Spring Data 会忽略 find 和 By 之间的文字。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockByIdAndUserId(Long id, Long userId);


    /**
     * 只有 PENDING 的订单才会被改为 PAID（第二层幂等）。返回 1 = 已更新；0 = 订单不是 PENDING。
     *
     * <p>UPDATE orders SET status = 'PAID', ... WHERE id = ? AND status = 'PENDING'
     *
     * <p>判断和修改在同一条 SQL 里，由数据库保证原子性；而"先查出实体、在 Java 里判断、再保存"，
     * 判断和保存之间可能被其他请求插入修改。
     *
     * <p>这是批量更新语句，不经过实体对象，@Version 不会自动加 1，所以手动写 version = version + 1，
     * 让同时在修改这个订单的其他请求因版本不一致而失败。
     */
    @Modifying
    @Query("UPDATE Order o SET o.status = dev.orderpay.entity.order.OrderStatus.PAID, "
            + "o.paidAt = :paidAt, o.updatedAt = :paidAt, o.version = o.version + 1 "
            + "WHERE o.id = :id AND o.status = dev.orderpay.entity.order.OrderStatus.PENDING")
    int markPaidIfPending(@Param("id") Long id, @Param("paidAt") Instant paidAt);
}