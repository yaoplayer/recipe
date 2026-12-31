package com.recipeai.llm;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DietaryRulesTest {

    @Test
    void vegetarianAllowsEggButRejectsChickenAndBeef() {
        assertThat(DietaryRules.isCompatible("番茄炒蛋 鸡蛋 番茄", List.of("素食"), List.of())).isTrue();

        List<String> violations = DietaryRules.violations("番茄牛腩 牛腩 番茄", List.of("素食"), List.of());
        assertThat(violations).isNotEmpty();
        assertThat(violations.get(0)).contains("素食").contains("牛腩");
    }

    @Test
    void veganRejectsEggAndDairy() {
        List<String> violations = DietaryRules.violations("鸡蛋 牛奶 西兰花", List.of("纯素"), List.of());
        assertThat(violations).anyMatch(item -> item.contains("纯素") && item.contains("鸡蛋"));
        assertThat(violations).anyMatch(item -> item.contains("纯素") && item.contains("牛奶"));
    }

    @Test
    void avoidTermsAreCheckedInTheWholeCoreText() {
        List<String> violations = DietaryRules.violations(
                "出锅前撒一把香菜。", List.of(), List.of("香菜", "花生"));
        assertThat(violations).hasSize(1);
        assertThat(violations.get(0)).contains("忌口食材「香菜」");
    }

    @Test
    void glutenFreeAndNoSpicyAreEnforcedByKeywordLists() {
        List<String> violations = DietaryRules.violations(
                "食材：生抽、干辣椒、花椒、面条", List.of("无麸质", "不吃辣"), List.of());
        assertThat(violations).anyMatch(item -> item.contains("无麸质"));
        assertThat(violations).anyMatch(item -> item.contains("不吃辣"));
    }

    @Test
    void fishFragrantPorkIsNotMisclassifiedAsSeafood() {
        assertThat(DietaryRules.isCompatible("鱼香肉丝 猪里脊 木耳 青椒 香醋", List.of("无海鲜"), List.of()))
                .isTrue();
        assertThat(DietaryRules.isCompatible("白灼基围虾 虾仁", List.of("无海鲜"), List.of()))
                .isFalse();
    }

    @Test
    void halalRejectsPorkIncludingLardAndBacon() {
        assertThat(DietaryRules.isCompatible("清炒时蔬 盐 食用油", List.of("清真"), List.of())).isTrue();
        assertThat(DietaryRules.isCompatible("培根 猪油 青菜", List.of("清真"), List.of())).isFalse();
    }
}
