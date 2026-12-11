package dev.orderpay.entity.order;

/**
 * 一行订单明细的输入数据，由 service 根据商品表查出的价格组装，再交给 {@link Order}。
 *
 * <p>价格来自数据库里的商品，而不是前端请求，所以前端无法篡改金额。
 *
 * @param productId   商品 id
 * @param productName 下单时的商品名
 * @param unitPrice   下单时的单价，单位：分
 * @param currency    商品币种，必须和订单币种一致
 * @param quantity    购买数量，必须大于 0
 */
public record OrderItemDraft(Long productId, String productName, long unitPrice, String currency, int quantity) {
}
