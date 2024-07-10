package com.tianji.trade.mapper;

import com.tianji.trade.domain.po.Order;
import com.tianji.trade.service.IOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class OrderMapperTest {

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private IOrderService orderService;
    @Test
    void getById() {
        Order order = orderMapper.getById(1L);
        System.out.println("order = " + order);
    }
}