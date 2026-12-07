package com.smartedu.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.common.result.PageResult;
import com.smartedu.dto.AdminCreateUserRequest;
import com.smartedu.entity.User;
import com.smartedu.mapper.UserMapper;
import com.smartedu.vo.AdminUserVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserServiceTest {

    private UserMapper userMapper;
    private PasswordEncoder passwordEncoder;
    private AdminUserService service;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        service = new AdminUserService(userMapper, passwordEncoder);
    }

    @Test
    void listMapsUsersAndNeverExposesPassword() {
        Page<User> page = new Page<>(1, 20);
        page.setRecords(List.of(user(1L, "stu001", "STUDENT", 1)));
        page.setTotal(1);
        when(userMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<AdminUserVO> result = service.list(1, 20, "stu", "STUDENT", 1);

        assertEquals(1, result.getTotal());
        assertEquals("stu001", result.getList().get(0).getUsername());
        assertEquals("STUDENT", result.getList().get(0).getRole());
    }

    @Test
    void createEncodesPasswordAndActivatesAccount() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("secret1")).thenReturn("bcrypt-hash");
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            ((User) invocation.getArgument(0)).setId(5L);
            return 1;
        });

        Long id = service.create(request("TEACHER", "teacher009", "secret1"));

        assertEquals(5L, id);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(captor.capture());
        assertEquals("bcrypt-hash", captor.getValue().getPassword());
        assertEquals(1, captor.getValue().getStatus());
        assertEquals("TEACHER", captor.getValue().getRole());
    }

    @Test
    void createRejectsDuplicateUsername() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThrows(BusinessException.class,
                () -> service.create(request("STUDENT", "stu001", "secret1")));
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void createRejectsUnknownRole() {
        assertThrows(BusinessException.class,
                () -> service.create(request("ROOT", "root001", "secret1")));
    }

    @Test
    void changeRoleRejectsSelf() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.changeRole(1L, "STUDENT", 1L));
        assertEquals(400, error.getCode());
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    void changeRoleRejectsDemotingLastEnabledAdmin() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, "admin", "ADMIN", 1));
        when(userMapper.selectCount(any())).thenReturn(0L);

        assertThrows(BusinessException.class, () -> service.changeRole(1L, "TEACHER", 2L));
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    void changeRoleSucceedsWhenAnotherAdminExists() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "admin2", "ADMIN", 1));
        when(userMapper.selectCount(any())).thenReturn(1L);

        service.changeRole(2L, "TEACHER", 1L);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals("TEACHER", captor.getValue().getRole());
    }

    @Test
    void changeStatusRejectsDisablingLastEnabledAdmin() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "admin2", "ADMIN", 1));
        when(userMapper.selectCount(any())).thenReturn(0L);

        assertThrows(BusinessException.class, () -> service.changeStatus(2L, 0, 1L));
    }

    @Test
    void changeStatusRejectsInvalidValue() {
        assertThrows(BusinessException.class, () -> service.changeStatus(2L, 5, 1L));
    }

    @Test
    void resetPasswordEncodesNewPassword() {
        when(userMapper.selectById(3L)).thenReturn(user(3L, "stu003", "STUDENT", 1));
        when(passwordEncoder.encode("newpass1")).thenReturn("new-hash");

        service.resetPassword(3L, "newpass1");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals("new-hash", captor.getValue().getPassword());
    }

    @Test
    void resetPasswordRejectsTooShortPassword() {
        assertThrows(BusinessException.class, () -> service.resetPassword(3L, "123"));
    }

    private static AdminCreateUserRequest request(String role, String username, String password) {
        AdminCreateUserRequest request = new AdminCreateUserRequest();
        request.setUsername(username);
        request.setPassword(password);
        request.setRealName("测试用户");
        request.setRole(role);
        return request;
    }

    private static User user(Long id, String username, String role, int status) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setPassword("hash");
        user.setRealName("测试用户");
        user.setRole(role);
        user.setStatus(status);
        return user;
    }
}
