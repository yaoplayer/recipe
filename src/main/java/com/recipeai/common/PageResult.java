package com.recipeai.common;

import java.util.List;

public record PageResult<T>(List<T> items, long total, int page, int size, int pages) {

    public static <T> PageResult<T> of(List<T> items, long total, int page, int size) {
        int pages = size <= 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PageResult<>(items, total, page, size, pages);
    }
}
