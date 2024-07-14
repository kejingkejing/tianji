package com.tianji.learning.service;

import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;

/**
 * <p>
 * 互动提问的问题表 服务类
 * </p>
 *
 * @author wutong
 * @since 2024-07-14
 */
public interface IInteractionQuestionService extends IService<InteractionQuestion> {

    void addQuestion(QuestionFormDTO dto);

    PageDTO<QuestionVO> pageQueryQuestion(QuestionPageQuery query);

    QuestionVO getQuestionById(Long id);

    PageDTO<QuestionAdminVO> pageQueryAdmin(QuestionAdminPageQuery query);

    void hiddenQuestionById(Long id, Boolean hidden);

    QuestionAdminVO queryQuestionByIdAdmin(Long id);

    void updateQuestionById(Long id, QuestionFormDTO dto);

    void deleteQuestionById(Long id);
}
