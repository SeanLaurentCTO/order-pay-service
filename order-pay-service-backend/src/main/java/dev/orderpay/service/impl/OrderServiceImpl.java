package dev.orderpay.service.impl;

import dev.orderpay.dao.OrderRepository;
import dev.orderpay.dao.ProductRepository;
import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderItemDraft;
import dev.orderpay.entity.product.Product;
import dev.orderpay.exception.BadRequestException;
import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.request.OrderItemRequest;
import dev.orderpay.response.OrderResponse;
import dev.orderpay.service.OrderNoGenerator;
import dev.orderpay.service.OrderService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderServiceImpl implements OrderService {
    /** 合并重复商品后，单个商品的数量上限，和 OrderItemRequest 的 @Max(99) 一致。 */
    private static final int MAX_QUANTITY = 99;

    private final OrderRepository orders;
    private final ProductRepository products;
    private final OrderNoGenerator orderNoGenerator;

    OrderServiceImpl(OrderRepository orders, ProductRepository products, OrderNoGenerator orderNoGenerator) {
        this.orders = orders;
        this.products = products;
        this.orderNoGenerator = orderNoGenerator;
    }

    /**
     * 下单。整个方法在一个事务里：订单和明细要么一起保存，要么一起回滚。
     */
    @Override
    @Transactional
    public OrderResponse create(Long userId, CreateOrderRequest request) {
        // 1. 合并重复商品（决定 1A）。LinkedHashMap 保持请求里的先后顺序。
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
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

        // 4. 订单币种取第一个商品的币种。商品币种不一致时，Order 构造方法会拒绝（400）
        String currency = drafts.get(0).currency();

        // 5. 创建订单：状态 PENDING，总价由实体计算
        Order order = new Order(orderNoGenerator.next(), userId, currency, normalizeNote(request.note()), drafts);

        // 6. 保存。cascade = ALL，明细会一起插入，不需要 OrderItemRepository
        Order saved = orders.save(order);

        // 7. 在事务内转换成 DTO（items 是懒加载集合，事务外不能读）
        return OrderResponse.from(saved);
    }

    /** 空白备注存为 null，避免数据库里出现 "" 和 "   "。 */
    private static String normalizeNote(String note) {
        return (note == null || note.isBlank()) ? null : note.strip();
    }
}
