package com.recipeai.dto.revision;

import java.time.LocalDateTime;
import java.util.List;

/** 一道菜谱所属的改写版本链：从原始菜谱出发，按时间顺序列出每一次改写产物。 */
public record RecipeVersionsView(
        Long currentId,
        Long rootId,
        List<VersionItem> versions
) {
    public record VersionItem(
            Long recipeId,
            String title,
            String instruction,
            LocalDateTime createdAt,
            boolean current
    ) {
    }
}
