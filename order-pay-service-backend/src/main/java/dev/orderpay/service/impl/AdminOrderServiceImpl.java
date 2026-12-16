package dev.orderpay.service.impl;

import dev.orderpay.dao.OrderRepository;
import dev.orderpay.dao.OrderSpecifications;
import dev.orderpay.dao.PaymentRepository;
import dev.orderpay.entity.order.Order;
import dev.orderpay.exception.BadRequestException;
import dev.orderpay.exception.NotFoundException;
import dev.orderpay.request.AdminOrderFilter;
import dev.orderpay.response.AdminOrderDetailResponse;
import dev.orderpay.response.AdminOrderSummaryResponse;
import dev.orderpay.response.PageResponse;
import dev.orderpay.service.AdminOrderService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminOrderServiceImpl implements AdminOrderService {

    /**
     * 固定排序：created_at DESC, id DESC，不让调用方指定。
     * 加上 id，让同一时刻创建的订单顺序稳定，翻页时不会重复或遗漏。
     */
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final OrderRepository orders;
    private final PaymentRepository payments;

    AdminOrderServiceImpl(OrderRepository orders, PaymentRepository payments) {
        this.orders = orders;
        this.payments = payments;
    }

    /**
     * 注意：按 status + 时间查询时，现有索引 (user_id, created_at, id) 用不上（最左列是 user_id）。
     * 这是有意的：M5 会用 100 万条数据对比加 (status, created_at, id) 索引前后的耗时。
     */
    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminOrderSummaryResponse> search(AdminOrderFilter filter, int page, int size) {
        if (filter.from() != null && filter.to() != null && !filter.from().isBefore(filter.to())) {
            throw new BadRequestException("'from' must be earlier than 'to'");
        }
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        // findAll(spec, pageable)：一条查当前页，必要时再一条 COUNT，两条都带同样的 WHERE
        return PageResponse.from(
                orders.findAll(OrderSpecifications.matching(filter), pageable)
                        .map(AdminOrderSummaryResponse::from));
    }

    /** 不校验归属：管理员可以看任意订单。权限由 SecurityConfig 的 /api/admin/** 规则保证。 */
    @Override
    @Transactional(readOnly = true)
    public AdminOrderDetailResponse get(Long orderId) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        return AdminOrderDetailResponse.from(order, payments.findByOrderIdOrderByIdAsc(orderId));
    }
}
