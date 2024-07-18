package com.tianji.learning.mq.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor(staticName = "of")
public class SignInMessage {
    private Long userId;
    private Integer point;
}
