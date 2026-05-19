package com.tianji.learning;

import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;


@SpringBootTest(properties = {
        "spring.cloud.nacos.config.enabled=false",   // 禁用 Nacos
        "spring.redis.host=localhost",               // 你的实际 Redis IP
        "spring.redis.port=6379"
})
@ActiveProfiles("test")
class RedisSimpleTest {

    @MockBean
    private RedissonClient redissonClient;      // Mock 掉 Redisson，避免真实连接

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void testPutAndGetFromRedis() {
        String key = "test:demo";
        String field = "name";
        String value = "张三";

        // 存
        redisTemplate.opsForHash().put(key, field, value);
        // 取
        Object result = redisTemplate.opsForHash().get(key, field);

        System.out.println("存入的值：" + value);
        System.out.println("取出的值：" + result);

        assert value.equals(result);

        // 清理
        redisTemplate.delete(key);
        System.out.println("测试通过！");
    }
}