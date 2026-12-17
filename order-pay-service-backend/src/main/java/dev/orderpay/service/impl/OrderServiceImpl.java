package dev.orderpay.service.impl;

import dev.orderpay.dao.OrderRepository;
import dev.orderpay.dao.PaymentRepository;
import dev.orderpay.dao.ProductRepository;
import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderItemDraft;
import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.entity.payment.Payment;
import dev.orderpay.entity.payment.PaymentStatus;
import dev.orderpay.entity.product.Product;
import dev.orderpay.exception.BadRequestException;
import dev.orderpay.exception.ConflictException;
import dev.orderpay.exception.NotFoundException;
import dev.orderpay.gateway.StripeGateway;
import dev.orderpay.gateway.StripeGateway.CheckoutSessionData;
import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.request.OrderItemRequest;
import dev.orderpay.request.UpdateOrderRequest;
import dev.orderpay.response.OrderResponse;
import dev.orderpay.response.OrderSummaryResponse;
import dev.orderpay.response.PageResponse;
import dev.orderpay.service.OrderNoGenerator;
import dev.orderpay.service.OrderService;
import dev.orderpay.service.PaymentSettlementService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OrderServiceImpl implements OrderService {

    /** 合并重复商品后，单个商品的数量上限，和 OrderItemRequest 的 @Max(99) 一致。 */
    private static final int MAX_QUANTITY = 99;

    /** "进行中"的支付状态，和 CheckoutServiceImpl 一致。 */
    private static final List<PaymentStatus> IN_PROGRESS = List.of(PaymentStatus.CREATED, PaymentStatus.OPEN);

    /** CREATED 记录在这段时间内，认为另一个请求正在调用 Stripe，和 CheckoutServiceImpl 一致。 */
    private static final Duration CREATING_TIMEOUT = Duration.ofMinutes(2);

    /** 修改还是取消：决定"已取消"时是否直接返回，以及错误信息里的动词。 */
    private enum Action {
        UPDATE("modified"),
        CANCEL("cancelled");

        private final String verb;

        Action(String verb) {
            this.verb = verb;
        }
    }

    /** 第①段的结果：要么订单已经取消、直接返回；要么带着需要关闭的支付页继续。 */
    private record Inspection(OrderResponse alreadyDone, Long paymentId, String sessionId) {
    }

    /** 第③段的结果：成功时带订单；有冲突时带原因，在事务提交后再抛出 409。 */
    private record Outcome(OrderResponse response, String conflict) {
    }

    private final OrderRepository orders;
    private final ProductRepository products;
    private final PaymentRepository payments;
    private final OrderNoGenerator orderNoGenerator;
    private final StripeGateway stripe;
    private final PaymentSettlementService settlement;
    private final TransactionTemplate tx;

    OrderServiceImpl(OrderRepository orders, ProductRepository products, PaymentRepository payments,
                     OrderNoGenerator orderNoGenerator, StripeGateway stripe,
                     PaymentSettlementService settlement, TransactionTemplate tx) {
        this.orders = orders;
        this.products = products;
        this.payments = payments;
        this.orderNoGenerator = orderNoGenerator;
        this.stripe = stripe;
        this.settlement = settlement;
        this.tx = tx;
    }

    /**
     * 下单。整个方法在一个事务里：订单和明细要么一起保存，要么一起回滚。
     */
    @Override
    @Transactional
    public OrderResponse create(Long userId, CreateOrderRequest request) {
        // 1~3. 合并重复商品、查商品、用数据库里的价格组装明细
        List<OrderItemDraft> drafts = buildDrafts(request.items());

        // 4. 订单币种取第一个商品的币种。商品币种不一致时，Order 构造方法会拒绝（400）
        String currency = drafts.get(0).currency();

        // 5. 创建订单：状态 PENDING，总价由实体计算
        Order order = new Order(orderNoGenerator.next(), userId, currency, normalizeNote(request.note()), drafts);

        // 6. 保存。cascade = ALL，明细会一起插入，不需要 OrderItemRepository
        Order saved = orders.save(order);

        // 7. 在事务内转换成 DTO（items 是懒加载集合，事务外不能读）
        return OrderResponse.from(saved);
    }

    /**
     * 我的订单列表。
     *
     * <p>PageRequest.of(page, size) 只带分页、不带排序，排序已经固定在 Repository 的方法名里，
     * 前端无法指定排序字段。
     */
    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listMine(Long userId, OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Order> result = (status == null)
                ? orders.findByUserIdOrderByCreatedAtDescIdDesc(userId, pageable)
                : orders.findByUserIdAndStatusOrderByCreatedAtDescIdDesc(userId, status, pageable);
        // Page.map：把每一项从 Order 转成摘要，分页信息保持不变
        return PageResponse.from(result.map(OrderSummaryResponse::from));
    }

    /**
     * 我的订单详情。
     *
     * <p>查不到时不区分"不存在"和"属于别人"，统一返回 404，不泄露别人的订单是否存在。
     * OrderResponse.from 会读取明细（多一次查询），所以要在事务内调用。
     */
    @Override
    @Transactional(readOnly = true)
    public OrderResponse getMine(Long userId, Long orderId) {
        Order order = orders.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        return OrderResponse.from(order);
    }

    /**
     * 修改订单。不加 @Transactional：方法中间要调用 Stripe，事务由 modify() 用 TransactionTemplate 分段控制。
     */
    @Override
    public OrderResponse update(Long userId, Long orderId, UpdateOrderRequest request) {
        // 先组装明细：商品不存在或已下架 → 400，在调用 Stripe 之前就失败，不会白白关掉用户的支付页
        List<OrderItemDraft> drafts = buildDrafts(request.items());
        String note = normalizeNote(request.note());
        return modify(userId, orderId, Action.UPDATE, request.version(),
                order -> order.replaceItems(drafts, note));
    }

    /** 取消订单。取消不要求 version：它不覆盖任何字段，不存在"更新丢失"的问题。 */
    @Override
    public OrderResponse cancel(Long userId, Long orderId) {
        return modify(userId, orderId, Action.CANCEL, null, Order::cancel);
    }

    /**
     * 修改和取消共用的流程，和 checkout 一样分段执行：
     *
     * <pre>
     * ① 短事务：校验订单，找出需要关闭的支付页
     * ② 事务外：调用 Stripe 让支付页失效（决定 1A）
     * ③ 短事务：锁订单 → 按 Stripe 的结果更新支付 → 再校验一次 → 修改或取消
     * </pre>
     *
     * <p>为什么必须先关支付页：改价后用户回到旧支付页付款，金额就对不上；取消后支付页还能付款，钱就多收了。
     */
    private OrderResponse modify(Long userId, Long orderId, Action action, Long expectedVersion,
                                 Consumer<Order> change) {
        // ①
        Inspection inspection = tx.execute(status -> inspect(userId, orderId, action, expectedVersion));
        if (inspection.alreadyDone() != null) {
            return inspection.alreadyDone();  // 决定 3A：已取消，直接返回当前状态，不调用 Stripe、不改数据库
        }

        // ② 没有进行中的支付页时跳过。Stripe 故障 → 502，订单保持不变
        CheckoutSessionData session = (inspection.sessionId() == null)
                ? null
                : stripe.expireCheckoutSession(inspection.sessionId());

        // ③
        Outcome outcome = tx.execute(status ->
                apply(userId, orderId, action, expectedVersion, inspection.paymentId(), session, change));

        // 事务已经提交（例如补记的付款），这时再抛出 409
        if (outcome.conflict() != null) {
            throw new ConflictException(outcome.conflict());
        }
        return outcome.response();
    }

    /** 第①段：校验订单，找出需要关闭的支付页。这一段没有修改任何数据，可以直接抛异常。 */
    private Inspection inspect(Long userId, Long orderId, Action action, Long expectedVersion) {
        Order order = orders.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        if (isAlreadyCancelled(order, action)) {
            return new Inspection(OrderResponse.from(order), null, null);
        }
        String conflict = conflictOf(order, action, expectedVersion);
        if (conflict != null) {
            throw new ConflictException(conflict);
        }

        Optional<Payment> current = payments.findFirstByOrderIdAndStatusInOrderByIdDesc(orderId, IN_PROGRESS);
        if (current.isEmpty()) {
            return new Inspection(null, null, null);
        }
        Payment payment = current.get();
        if (payment.getStatus() == PaymentStatus.OPEN) {
            return new Inspection(null, payment.getId(), payment.getStripeSessionId());
        }
        if (isCreating(payment, Instant.now())) {
            // 另一个请求正在调用 Stripe 创建支付页，还没有 session id 可以关闭，稍后重试
            throw new ConflictException("A payment is being created for this order, please retry shortly");
        }
        // 超时的 CREATED：上次调用 Stripe 时崩溃了，链接没有返回给任何人，第③段直接作废
        return new Inspection(null, null, null);
    }

    /**
     * 第③段。这一段可能已经修改了数据（如补记付款、标记支付过期），这些修改必须提交，
     * 所以发现冲突时不抛异常，而是返回 Outcome.conflict，由 modify() 在事务提交后抛出。
     */
    private Outcome apply(Long userId, Long orderId, Action action, Long expectedVersion,
                          Long paymentId, CheckoutSessionData session, Consumer<Order> change) {
        // SELECT ... FOR UPDATE：和 checkout、其他修改请求排队
        Order order = orders.findWithLockByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));

        // 1. 先按 Stripe 的回复更新支付页
        if (paymentId != null) {
            Payment payment = payments.findById(paymentId).orElseThrow();
            // 不是 OPEN：第②段期间 Webhook 已经处理过了，以数据库为准，交给下面的订单校验
            if (payment.getStatus() == PaymentStatus.OPEN) {
                if ("expired".equals(session.status())) {
                    payment.expire();  // 支付页已失效，可以继续修改或取消
                } else if ("complete".equals(session.status()) && "paid".equals(session.paymentStatus())) {
                    // 用户刚好付完款：补记为 PAID（和 Webhook 走同一段逻辑），然后拒绝本次操作
                    settlement.settlePaid(payment, session);
                    return new Outcome(null, "Order has already been paid and cannot be " + action.verb);
                } else {
                    // complete + unpaid：银行转账等，钱还在路上，不能修改或取消
                    return new Outcome(null, "The previous payment is still being processed, please retry later");
                }
            }
        }

        // 2. 再校验一次订单：第②段期间，订单可能被 Webhook 改成 PAID，或被另一个请求取消、修改
        if (isAlreadyCancelled(order, action)) {
            return new Outcome(OrderResponse.from(order), null);
        }
        String conflict = conflictOf(order, action, expectedVersion);
        if (conflict != null) {
            return new Outcome(null, conflict);
        }

        // 3. 第②段期间，用户可能又点了"去支付"，生成了新的支付页，再查一次
        Optional<Payment> current = payments.findFirstByOrderIdAndStatusInOrderByIdDesc(orderId, IN_PROGRESS);
        if (current.isPresent()) {
            Payment payment = current.get();
            if (payment.getStatus() == PaymentStatus.OPEN || isCreating(payment, Instant.now())) {
                return new Outcome(null, "A payment for this order is in progress, please retry later");
            }
            payment.abandon();  // 超时的 CREATED
        }

        // 4. 修改或取消。状态规则由实体方法保证
        change.accept(order);

        // flush：立即执行 UPDATE，Hibernate 会把实体上的 version 加 1。
        // 不 flush 的话，UPDATE 要等事务提交时才执行，这里返回给前端的还是旧的 version
        orders.flush();
        return new Outcome(OrderResponse.from(order), null);
    }

    /** 取消操作遇到已取消的订单：幂等，直接返回当前状态（决定 3A）。修改操作不适用。 */
    private static boolean isAlreadyCancelled(Order order, Action action) {
        return action == Action.CANCEL && order.getStatus() == OrderStatus.CANCELLED;
    }

    /** 订单能否修改或取消。返回 null 表示可以，否则返回 409 的原因。 */
    private static String conflictOf(Order order, Action action, Long expectedVersion) {
        if (order.getStatus() != OrderStatus.PENDING) {
            return "Only pending orders can be " + action.verb + ", this order is " + order.getStatus();
        }
        // 决定 2A：@Version 只能发现"同一事务读取之后"的并发修改，
        // 发现不了"用户打开页面之后"的修改，所以要用客户端带来的 version 手动比较
        if (expectedVersion != null && expectedVersion != order.getVersion()) {
            return "Order has been changed (current version " + order.getVersion()
                    + "), please reload and try again";
        }
        return null;
    }

    /** CREATED 且还没超时：另一个请求正在调用 Stripe。 */
    private static boolean isCreating(Payment payment, Instant now) {
        return payment.getStatus() == PaymentStatus.CREATED
                && payment.getCreatedAt().isAfter(now.minus(CREATING_TIMEOUT));
    }

    /**
     * 下单和修改共用：合并重复商品 → 一次查出所有商品 → 用数据库里的价格组装明细。
     *
     * @throws BadRequestException 合并后数量超过 99，或商品不存在、已下架（400）
     */
    private List<OrderItemDraft> buildDrafts(List<OrderItemRequest> items) {
        // 1. 合并重复商品（决定 1A）。LinkedHashMap 保持请求里的先后顺序
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : items) {
            quantities.merge(item.productId(), item.quantity(), Integer::sum);
        }
        // 合并后数量可能超过 99，例如 60 + 50，单独再检查一次
        quantities.forEach((productId, quantity) -> {
            if (quantity > MAX_QUANTITY) {
                throw new BadRequestException(
                        "Quantity of product " + productId + " must not exceed " + MAX_QUANTITY);
            }
        });

        // 2. 一条 SQL 查出所有商品：WHERE id IN (...)，避免循环里逐个查询（N+1）
        Map<Long, Product> found = products.findAllById(quantities.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        // 3. 用数据库里的价格组装明细；商品不存在或已下架 → 400
        List<OrderItemDraft> drafts = new ArrayList<>();
        quantities.forEach((productId, quantity) -> {
            Product product = found.get(productId);
            if (product == null || !product.isActive()) {
                throw new BadRequestException("Product " + productId + " is not available");
            }
            drafts.add(new OrderItemDraft(
                    product.getId(), product.getName(), product.getPrice(), product.getCurrency(), quantity));
        });
        return drafts;
    }

    /** 空白备注存为 null，避免数据库里出现 "" 和 "   "。 */
    private static String normalizeNote(String note) {
        return (note == null || note.isBlank()) ? null : note.strip();
    }
}
