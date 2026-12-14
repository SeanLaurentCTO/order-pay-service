package dev.orderpay.exception;

/** 调用 Stripe 失败，比如网络超时、Stripe 服务异常。返回 502，提示用户稍后重试。 */
public class PaymentProviderException extends RuntimeException {

    public PaymentProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
