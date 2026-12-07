package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.common.result.PageResult;
import com.smartedu.entity.AppErrorLog;
import com.smartedu.mapper.AppErrorLogMapper;
import com.smartedu.vo.AppErrorLogVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理员错误日志查询：列表不带堆栈，详情才返回。
 */
@Service
public class AdminErrorService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AppErrorLogMapper errorLogMapper;

    public AdminErrorService(AppErrorLogMapper errorLogMapper) {
        this.errorLogMapper = errorLogMapper;
    }

    public PageResult<AppErrorLogVO> list(int pageNum, int pageSize, String path, LocalDate from, LocalDate to) {
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        LambdaQueryWrapper<AppErrorLog> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(path)) {
            wrapper.like(AppErrorLog::getPath, path.trim());
        }
        if (from != null) {
            wrapper.ge(AppErrorLog::getOccurredAt, from.atStartOfDay());
        }
        if (to != null) {
            wrapper.lt(AppErrorLog::getOccurredAt, to.plusDays(1).atStartOfDay());
        }
        wrapper.orderByDesc(AppErrorLog::getOccurredAt);

        Page<AppErrorLog> result = errorLogMapper.selectPage(new Page<>(safePageNum, safePageSize), wrapper);
        List<AppErrorLogVO> list = new ArrayList<>();
        for (AppErrorLog error : result.getRecords()) {
            list.add(AdminStatsService.toErrorVo(error));
        }
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public AppErrorLogVO detail(Long id) {
        AppErrorLog error = errorLogMapper.selectById(id);
        if (error == null) {
            throw new BusinessException("错误日志不存在");
        }
        AppErrorLogVO vo = AdminStatsService.toErrorVo(error);
        vo.setStackTrace(error.getStackTrace());
        return vo;
    }
}
