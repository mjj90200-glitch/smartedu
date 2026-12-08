package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.entity.News;
import com.smartedu.mapper.NewsMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewsDraftServiceTest {

    private final NewsMapper newsMapper = mock(NewsMapper.class);
    private final NewsDraftService service = new NewsDraftService(newsMapper, new NewsDraftValidator(), new ObjectMapper());

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), News.class);
    }

    @Test
    void savesNewDraftAsUnpublished() {
        when(newsMapper.selectOne(any())).thenReturn(null);
        when(newsMapper.insert(any(News.class))).thenAnswer(inv -> {
            ((News) inv.getArgument(0)).setId(42L);
            return 1;
        });

        Long id = service.save(NewsDraftValidatorTest.valid());

        assertEquals(42L, id);
        ArgumentCaptor<News> captor = ArgumentCaptor.forClass(News.class);
        verify(newsMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getStatus());
        assertEquals(1, captor.getValue().getAiGenerated());
        assertEquals("https://www.ithome.com/1.htm", captor.getValue().getSourceUrl());
    }

    @Test
    void updatesExistingDraftBySourceUrl() {
        News existing = new News();
        existing.setId(7L);
        existing.setSourceUrl("https://www.ithome.com/1.htm");
        when(newsMapper.selectOne(any())).thenReturn(existing);

        Long id = service.save(NewsDraftValidatorTest.valid());

        assertEquals(7L, id);
        verify(newsMapper).updateById(existing);
    }
}
