package io.el12stu.RelaMind.rag;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;

/**
 * 创建上下文查询增强器的工厂
 */
public class RelaMindAppContextualQueryAugmenterFactory {

    public static ContextualQueryAugmenter createInstance() {
        PromptTemplate emptyContextPromptTemplate = new PromptTemplate("""
                当前检索结果里没有足够的个人记录来回答这个问题。
                请明确说明缺少历史证据，不要编造用户过去的经历、日期或行为模式。
                可以邀请用户补充时间范围或主题，或者先记录相关经历。
                """);
        return ContextualQueryAugmenter.builder()
                .allowEmptyContext(false)
                .emptyContextPromptTemplate(emptyContextPromptTemplate)
                .build();
    }
}
