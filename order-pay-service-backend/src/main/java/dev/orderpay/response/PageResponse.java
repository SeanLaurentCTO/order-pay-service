package dev.orderpay.response;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 通用的分页响应。
 *
 * <p>不直接返回 Spring 的 Page：它的 JSON 带有很多内部字段，而且 Spring Data 不保证结构稳定。
 *
 * @param <T> 每一项的类型，例如 OrderSummaryResponse
 */
public record PageResponse<T>(
        List<T> content,
        int page,           // 当前页，从 0 开始
        int size,           // 每页条数
        long totalElements, // 总条数
        int totalPages) {   // 总页数

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}