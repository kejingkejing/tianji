package com.tianji.learning;

import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
public class Test {

    public static void main(String[] args) {
        UUser uUser = new UUser("001");

    }

    static class UUser {
        private final String id;

        public UUser(String id) {
            this.id = id;
        }

    }
}