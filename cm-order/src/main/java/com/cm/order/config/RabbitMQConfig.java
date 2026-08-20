package com.cm.order.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class RabbitMQConfig {

    // 延迟队列相关常量
    public static final String ORDER_DELAY_EXCHANGE = "order.delay.exchange";
    public static final String ORDER_DELAY_QUEUE = "order.delay.queue";
    public static final String ORDER_DELAY_ROUTING_KEY = "order.delay.routing.key";

    // 死信队列（实际处理超时的队列）相关常量
    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String ORDER_CANCEL_QUEUE = "order.cancel.queue";
    public static final String ORDER_CANCEL_ROUTING_KEY = "order.cancel.routing.key";

    public static final String STOCK_EXCHANGE = "stock.exchange";
    public static final String STOCK_DEDUCT_QUEUE = "stock.deduct.queue";
    public static final String STOCK_RELEASE_QUEUE = "stock.release.queue";
    public static final String STOCK_DEDUCT_RESULT_QUEUE = "stock.deduct.result.queue";
    public static final String STOCK_DEDUCT_ROUTING_KEY = "stock.deduct";
    public static final String STOCK_RELEASE_ROUTING_KEY = "stock.release";
    public static final String STOCK_DEDUCT_SUCCESS_ROUTING_KEY = "stock.deduct.success";
    public static final String STOCK_DEDUCT_FAILED_ROUTING_KEY = "stock.deduct.failed";

    // 1. 正常交换机（用于接收死信）
    @Bean
    public DirectExchange orderExchange() {
        return new DirectExchange(ORDER_EXCHANGE);
    }

    // 2. 取消订单队列（死信目的地，消费者监听这个队列）
    @Bean
    public Queue orderCancelQueue() {
        return new Queue(ORDER_CANCEL_QUEUE);
    }

    // 3. 正常交换机和取消订单队列绑定
    @Bean
    public Binding orderCancelBinding() {
        return BindingBuilder.bind(orderCancelQueue()).to(orderExchange()).with(ORDER_CANCEL_ROUTING_KEY);
    }

    // 4. 延迟交换机
    @Bean
    public DirectExchange orderDelayExchange() {
        return new DirectExchange(ORDER_DELAY_EXCHANGE);
    }

    // 5. 延迟队列（设置TTL，并绑定死信交换机）
    @Bean
    public Queue orderDelayQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", ORDER_EXCHANGE); // 消息过期后发往哪个交换机
        args.put("x-dead-letter-routing-key", ORDER_CANCEL_ROUTING_KEY); // 消息过期后携带的RoutingKey
        args.put("x-message-ttl", 15 * 60 * 1000); // 设置消息过期时间，15分钟 (900000ms)
        return QueueBuilder.durable(ORDER_DELAY_QUEUE).withArguments(args).build();
    }

    // 6. 延迟交换机和延迟队列绑定
    @Bean
    public Binding orderDelayBinding() {
        return BindingBuilder.bind(orderDelayQueue()).to(orderDelayExchange()).with(ORDER_DELAY_ROUTING_KEY);
    }

    @Bean
    public DirectExchange stockExchange() {
        return new DirectExchange(STOCK_EXCHANGE);
    }

    @Bean
    public Queue stockDeductQueue() {
        return QueueBuilder.durable(STOCK_DEDUCT_QUEUE).build();
    }

    @Bean
    public Queue stockReleaseQueue() {
        return QueueBuilder.durable(STOCK_RELEASE_QUEUE).build();
    }

    @Bean
    public Queue stockDeductResultQueue() {
        return QueueBuilder.durable(STOCK_DEDUCT_RESULT_QUEUE).build();
    }

    @Bean
    public Binding stockDeductBinding() {
        return BindingBuilder.bind(stockDeductQueue()).to(stockExchange()).with(STOCK_DEDUCT_ROUTING_KEY);
    }

    @Bean
    public Binding stockReleaseBinding() {
        return BindingBuilder.bind(stockReleaseQueue()).to(stockExchange()).with(STOCK_RELEASE_ROUTING_KEY);
    }

    @Bean
    public Binding stockDeductSuccessBinding() {
        return BindingBuilder.bind(stockDeductResultQueue()).to(stockExchange()).with(STOCK_DEDUCT_SUCCESS_ROUTING_KEY);
    }

    @Bean
    public Binding stockDeductFailedBinding() {
        return BindingBuilder.bind(stockDeductResultQueue()).to(stockExchange()).with(STOCK_DEDUCT_FAILED_ROUTING_KEY);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
