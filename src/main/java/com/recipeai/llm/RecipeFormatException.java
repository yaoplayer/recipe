package com.recipeai.llm;

/** 大模型返回的原始文本无法被解析为符合约定的菜谱结构时抛出。 */
public class RecipeFormatException extends RuntimeException {

    public RecipeFormatException(String message) {
        super(message);
    }
}
