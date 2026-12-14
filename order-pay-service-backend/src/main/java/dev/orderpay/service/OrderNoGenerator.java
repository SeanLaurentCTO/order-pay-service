package dev.orderpay.service;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * 生成对外展示的订单号，格式：ORD-20261214-7F3K9Q。
 *
 * <p>随机部分用 32 个字符，去掉了容易看错的 0 O 1 I。6 位共 32^6 ≈ 10 亿种组合，
 * 同一天内重复的概率极低。万一重复，由数据库唯一约束 uk_orders_order_no 拦下（决定 3A：不重试）。
 *
 * <p>用 SecureRandom 而不是 Random：Random 的序列可以从已有的输出推算出来。
 */
@Component
public class OrderNoGenerator {

    private static final char[] ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final int RANDOM_LENGTH = 6;
    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE; // yyyyMMdd

    // SecureRandom 是线程安全的，整个应用共用一个实例即可
    private final SecureRandom random = new SecureRandom();

    public String next() {
        // 日期按 UTC 计算，和数据库里的时间保持一致
        StringBuilder sb = new StringBuilder("ORD-")
                .append(LocalDate.now(ZoneOffset.UTC).format(DATE))
                .append('-');
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}