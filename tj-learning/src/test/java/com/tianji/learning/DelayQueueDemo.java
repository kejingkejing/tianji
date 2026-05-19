package com.tianji.learning;

import lombok.Getter;

import java.util.concurrent.DelayQueue;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;

// 1. 定义延迟任务
class MyDelayedTask implements Delayed {
    @Getter
    private final String name;
    private final long executeTime; // 任务执行时间戳（毫秒）

    public MyDelayedTask(String name, long delayInSeconds) {
        this.name = name;
        this.executeTime = System.currentTimeMillis() + delayInSeconds * 1000;
    }

    @Override
    public long getDelay(TimeUnit unit) {
        long diff = executeTime - System.currentTimeMillis();
        return unit.convert(diff, TimeUnit.MILLISECONDS);
    }

    @Override
    public int compareTo(Delayed o) {
        if (o == this) return 0;
        long diff = this.getDelay(TimeUnit.MILLISECONDS) - o.getDelay(TimeUnit.MILLISECONDS);
        return (diff == 0) ? 0 : ((diff < 0) ? -1 : 1);
    }
}

public class DelayQueueDemo {
    public static void main(String[] args) throws InterruptedException {
        DelayQueue<MyDelayedTask> queue = new DelayQueue<>();

        // 2. 添加几个延迟任务
        queue.add(new MyDelayedTask("任务A", 5)); // 5 秒后执行
        queue.add(new MyDelayedTask("任务B", 3)); // 3 秒后执行
        queue.add(new MyDelayedTask("任务C", 8)); // 8 秒后执行

        System.out.println("开始等待延迟任务执行...");

        // 3. 消费延迟任务
        while (!queue.isEmpty()) {
            MyDelayedTask task = queue.take(); // take() 会阻塞直到任务到期
            System.out.println("执行任务：" + task.getName() + " 时间：" + System.currentTimeMillis()/1000);
        }

        System.out.println("所有任务执行完毕");
    }
}