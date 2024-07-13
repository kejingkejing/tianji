package com.tianji.learning.utils;

import lombok.Data;

import java.time.Duration;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;

@Data
public class DelayTask<T> implements Delayed {

    private T data;

    private long deadLine;

    public DelayTask(T data, Duration duration){
        //1s=1000ms
        this.data=data;
        deadLine = System.nanoTime() + duration.toNanos();
    }

    @Override
    public long getDelay(TimeUnit unit) {
        //跟当前时间
        long diff = Math.max(deadLine - System.nanoTime(),0);
        return unit.convert(diff,TimeUnit.NANOSECONDS);
    }

    @Override
    public int compareTo(Delayed o) {
        long diff = getDelay(TimeUnit.NANOSECONDS) - o.getDelay(TimeUnit.NANOSECONDS);
        if(diff>0){
            return 1;
        }else if(diff < 0){
            return -1;
        }else{
            return 0;
        }
    }
}
