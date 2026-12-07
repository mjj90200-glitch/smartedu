package com.smartedu.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.dto.RegisterRequest;
import com.smartedu.entity.User;
import com.smartedu.mapper.UserMapper;
import com.smartedu.security.JwtUtil;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceRegisterTest {

    private UserMapper userMapper;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        userService = new UserService(passwordEncoder, mock(JwtUtil.class));
        ReflectionTestUtils.setField(userService, "baseMapper", userMapper);
    }

    @Test
    void publicRegistrationCannotCreateAdmin() {
        RegisterRequest request = request("ADMIN", "admin999");

        assertThrows(BusinessException.class, () -> userService.register(request));
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void publicRegistrationAllowsStudent() {
        RegisterRequest request = request("STUDENT", "stu999");
        when(userMapper.selectOne(any())).thenReturn(null);
        when(passwordEncoder.encode("123456")).thenReturn("bcrypt-hash");

        userService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(captor.capture());
        assertEquals("STUDENT", captor.getValue().getRole());
        assertEquals("bcrypt-hash", captor.getValue().getPassword());
        assertEquals(1, captor.getValue().getStatus());
    }

    private static RegisterRequest request(String role, String username) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setPassword("123456");
        request.setRealName("测试用户");
        request.setRole(role);
        return request;
    }
}
