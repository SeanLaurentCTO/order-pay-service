package dev.orderpay.dao;

import dev.orderpay.entity.payment.StripeEvent;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StripeEventRepository extends JpaRepository<StripeEvent, String> {

    /**
     * 记录事件，返回影响的行数：1 = 第一次收到；0 = 已经收到过（主键冲突被忽略）。
     *
     * <p>为什么不用 save()：主键是我们自己给的，save() 会先 SELECT 判断是否存在，再 INSERT。
     * 两个相同事件同时到达时，可能都查到"不存在"，然后其中一个在提交时报主键冲突异常。
     * INSERT IGNORE 把"判断是否存在"和"插入"合成一条 SQL，由数据库保证原子性，
     * 并发时第二条会等第一条的事务提交，然后得到 0。
     *
     * <p>@Modifying：告诉 Spring Data 这是写操作，返回影响的行数，而不是查询结果。
     * nativeQuery = true：INSERT IGNORE 是 MySQL 语法，JPQL 里没有，所以写原生 SQL。
     */
    @Modifying
    @Query(value = "INSERT IGNORE INTO stripe_events (event_id, type, received_at) "
            + "VALUES (:eventId, :type, :receivedAt)", nativeQuery = true)
    int insertIgnore(@Param("eventId") String eventId,
                     @Param("type") String type,
                     @Param("receivedAt") Instant receivedAt);
}
