package dev.orderpay.dao;
import dev.orderpay.entity.payment.Payment;
import dev.orderpay.entity.payment.PaymentStatus;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 支付记录。 */
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** 按 Stripe 的 session id（cs_test_...）找支付记录。Webhook 事件里带的就是这个 id。 */
    Optional<Payment> findByStripeSessionId(String stripeSessionId);

    /**
     * 某订单最近一条处于指定状态的支付：
     * WHERE order_id = ? AND status IN (?, ?) ORDER BY id DESC LIMIT 1
     *
     * <p>创建支付时传入 CREATED 和 OPEN，找出"进行中"的那一条，用来复用。
     */
    Optional<Payment> findFirstByOrderIdAndStatusInOrderByIdDesc(Long orderId, Collection<PaymentStatus> statuses);
}