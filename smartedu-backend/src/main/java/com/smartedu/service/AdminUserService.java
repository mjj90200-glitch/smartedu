package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.common.result.PageResult;
import com.smartedu.dto.AdminCreateUserRequest;
import com.smartedu.entity.User;
import com.smartedu.mapper.UserMapper;
import com.smartedu.vo.AdminUserVO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 管理端用户管理。
 *
 * <p>用户只禁用不删除（逻辑删除 + 用户名唯一键的已知冲突）。
 * 不能修改自己的角色/状态，至少保留一个启用状态的 ADMIN。</p>
 */
@Service
public class AdminUserService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ROLES = Set.of("STUDENT", "TEACHER", "ADMIN");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public PageResult<AdminUserVO> list(int pageNum, int pageSize, String keyword, String role, Integer status) {
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String trimmed = keyword.trim();
            wrapper.and(q -> q.like(User::getUsername, trimmed).or().like(User::getRealName, trimmed));
        }
        if (StringUtils.hasText(role)) {
            wrapper.eq(User::getRole, normalizeRole(role));
        }
        if (status != null) {
            wrapper.eq(User::getStatus, status);
        }
        wrapper.orderByDesc(User::getCreatedAt);

        Page<User> result = userMapper.selectPage(new Page<>(safePageNum, safePageSize), wrapper);
        List<AdminUserVO> list = new ArrayList<>();
        for (User user : result.getRecords()) {
            list.add(toVo(user));
        }
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public Long create(AdminCreateUserRequest request) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        if (username.length() < 3 || username.length() > 50) {
            throw new BusinessException(400, "用户名长度必须在 3-50 之间");
        }
        String role = normalizeRole(request.getRole());
        validatePassword(request.getPassword());

        if (userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)) > 0) {
            throw new BusinessException(400, "用户名已存在");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setRole(role);
        user.setGrade(request.getGrade());
        user.setMajor(request.getMajor());
        user.setClassName(request.getClassName());
        user.setDepartment(request.getDepartment());
        user.setTitle(request.getTitle());
        user.setStatus(1);
        userMapper.insert(user);
        return user.getId();
    }

    public void changeRole(Long id, String role, Long operatorId) {
        String normalized = normalizeRole(role);
        assertNotSelf(id, operatorId);
        User user = requireUser(id);
        if (normalized.equals(user.getRole())) {
            return;
        }
        if ("ADMIN".equals(user.getRole()) && Integer.valueOf(1).equals(user.getStatus())) {
            assertNotLastEnabledAdmin(id);
        }
        user.setRole(normalized);
        userMapper.updateById(user);
    }

    public void changeStatus(Long id, Integer status, Long operatorId) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(400, "状态只能是 0 或 1");
        }
        assertNotSelf(id, operatorId);
        User user = requireUser(id);
        if (status == 0 && "ADMIN".equals(user.getRole()) && Integer.valueOf(1).equals(user.getStatus())) {
            assertNotLastEnabledAdmin(id);
        }
        user.setStatus(status);
        userMapper.updateById(user);
    }

    public void resetPassword(Long id, String newPassword) {
        validatePassword(newPassword);
        User user = requireUser(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }

    private User requireUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(400, "用户不存在");
        }
        return user;
    }

    private void assertNotSelf(Long id, Long operatorId) {
        if (operatorId != null && operatorId.equals(id)) {
            throw new BusinessException(400, "不能修改当前登录账号");
        }
    }

    private void assertNotLastEnabledAdmin(Long id) {
        long others = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "ADMIN")
                .eq(User::getStatus, 1)
                .ne(User::getId, id));
        if (others == 0) {
            throw new BusinessException(400, "至少保留一个启用状态的管理员");
        }
    }

    private static String normalizeRole(String role) {
        String normalized = role == null ? "" : role.trim().toUpperCase();
        if (!ROLES.contains(normalized)) {
            throw new BusinessException(400, "角色只能是 STUDENT、TEACHER 或 ADMIN");
        }
        return normalized;
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 6 || password.length() > 20) {
            throw new BusinessException(400, "密码长度必须在 6-20 之间");
        }
    }

    private static AdminUserVO toVo(User user) {
        AdminUserVO vo = new AdminUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setRole(user.getRole());
        vo.setGrade(user.getGrade());
        vo.setMajor(user.getMajor());
        vo.setClassName(user.getClassName());
        vo.setDepartment(user.getDepartment());
        vo.setTitle(user.getTitle());
        vo.setStatus(user.getStatus());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
