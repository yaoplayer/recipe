package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

/** 一次模型评测运行（结果 JSON 整体保存，便于回看对比）。 */
@Data
public class EvalRun {
    private Long id;
    private String provider;
    private String model;
    private String resultJson;
    private LocalDateTime createdAt;
}
