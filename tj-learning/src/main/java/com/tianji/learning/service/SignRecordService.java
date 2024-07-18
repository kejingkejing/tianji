package com.tianji.learning.service;

import com.tianji.learning.domain.vo.SignResultVO;
import org.springframework.stereotype.Service;

public interface SignRecordService {

    /**
     * 签到
     * @return
     */
    SignResultVO sign();
}
