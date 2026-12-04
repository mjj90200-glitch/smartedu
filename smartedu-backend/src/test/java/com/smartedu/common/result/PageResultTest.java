package com.smartedu.common.result;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class PageResultTest {

    @Test
    void ofKeepsFields() {
        List<String> items = List.of("a", "b");

        PageResult<String> result = PageResult.of(items, 25L, 2L, 10L);

        assertSame(items, result.getList());
        assertEquals(25L, result.getTotal());
        assertEquals(2L, result.getPageNum());
        assertEquals(10L, result.getPageSize());
    }

    @Test
    void fromMybatisPage() {
        Page<String> page = new Page<>(3, 20);
        page.setRecords(List.of("x"));
        page.setTotal(41L);

        PageResult<String> result = PageResult.from(page);

        assertEquals(List.of("x"), result.getList());
        assertEquals(41L, result.getTotal());
        assertEquals(3L, result.getPageNum());
        assertEquals(20L, result.getPageSize());
    }
}
