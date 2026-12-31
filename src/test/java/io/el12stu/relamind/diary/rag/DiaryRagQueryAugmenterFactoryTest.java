package io.el12stu.relamind.diary.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.rag.Query;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DiaryRagQueryAugmenterFactoryTest {

    @Test
    void emptyRetrievalContextExplainsThatThereIsNoEvidence() {
        var augmenter = DiaryRagQueryAugmenterFactory.createInstance();

        var prompt = augmenter.augment(new Query("我之前什么时候开始跑步？"), List.of());

        assertThat(prompt.text())
                .contains("没有足够的个人记录")
                .contains("不要编造用户过去的经历");
    }
}
