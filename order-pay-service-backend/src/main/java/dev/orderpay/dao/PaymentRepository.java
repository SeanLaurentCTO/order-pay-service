package dev.orderpay.dao;
import dev.orderpay.entity.payment.Payment;
import dev.orderpay.entity.payment.PaymentStatus;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 支付记录。明天写 Webhook 时，会再加按 stripe_session_id 查询的方法。 */
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /**
     * 某订单最近一条处于指定状态的支付：
     * WHERE order_id = ? AND status IN (?, ?) ORDER BY id DESC LIMIT 1
     *
     * <p>创建支付时传入 CREATED 和 OPEN，找出"进行中"的那一条，用来复用。
     */
    Optional<Payment> findFirstByOrderIdAndStatusInOrderByIdDesc(Long orderId, Collection<PaymentStatus> statuses);
}