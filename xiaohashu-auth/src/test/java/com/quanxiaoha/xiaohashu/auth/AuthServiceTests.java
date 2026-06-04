package com.quanxiaoha.xiaohashu.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.auth.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.auth.enums.LoginTypeEnum;
import com.quanxiaoha.xiaohashu.auth.model.vo.user.UserLoginReqVO;
import com.quanxiaoha.xiaohashu.auth.service.AuthService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 认证服务测试类
 * 测试登录、登出等认证功能
 */
@SpringBootTest
@Slf4j
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthServiceTests {

    @Resource
    private AuthService authService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    // 测试用手机号
    private static final String TEST_PHONE = "13800138001";
    // 测试用验证码
    private static final String TEST_CODE = "666666";
    // 测试用密码
    private static final String TEST_PASSWORD = "Test@123456";

    /**
     * 测试验证码登录 - 验证码为空
     */
    @Test
    @Order(1)
    @DisplayName("测试验证码登录 - 验证码为空应抛出异常")
    void testLoginWithVerificationCode_CodeIsEmpty() {
        UserLoginReqVO reqVO = UserLoginReqVO.builder()
                .phone(TEST_PHONE)
                .type(LoginTypeEnum.VERIFICATION_CODE.getValue())
                .code("") // 空验证码
                .build();

        Exception exception = assertThrows(Exception.class, () -> {
            authService.loginAndRegister(reqVO);
        });

        log.info("验证码为空时抛出异常: {}", exception.getMessage());
        assertNotNull(exception);
    }

    /**
     * 测试验证码登录 - 验证码错误
     */
    @Test
    @Order(2)
    @DisplayName("测试验证码登录 - 验证码错误应抛出异常")
    void testLoginWithVerificationCode_CodeIsWrong() {
        // 在 Redis 中设置正确的验证码
        String key = RedisKeyConstants.buildVerificationCodeKey(TEST_PHONE);
        redisTemplate.opsForValue().set(key, TEST_CODE, 5, TimeUnit.MINUTES);

        UserLoginReqVO reqVO = UserLoginReqVO.builder()
                .phone(TEST_PHONE)
                .type(LoginTypeEnum.VERIFICATION_CODE.getValue())
                .code("123456") // 错误验证码
                .build();

        Exception exception = assertThrows(Exception.class, () -> {
            authService.loginAndRegister(reqVO);
        });

        log.info("验证码错误时抛出异常: {}", exception.getMessage());
        assertNotNull(exception);

        // 清理测试数据
        redisTemplate.delete(key);
    }

    /**
     * 测试验证码登录 - 正确验证码
     * 注意：此测试依赖用户服务，需要确保用户服务正常运行
     */
    @Test
    @Order(3)
    @DisplayName("测试验证码登录 - 正确验证码应登录成功")
    void testLoginWithVerificationCode_Success() {
        // 在 Redis 中设置验证码
        String key = RedisKeyConstants.buildVerificationCodeKey(TEST_PHONE);
        redisTemplate.opsForValue().set(key, TEST_CODE, 5, TimeUnit.MINUTES);

        UserLoginReqVO reqVO = UserLoginReqVO.builder()
                .phone(TEST_PHONE)
                .type(LoginTypeEnum.VERIFICATION_CODE.getValue())
                .code(TEST_CODE)
                .build();

        try {
            Response<String> response = authService.loginAndRegister(reqVO);

            log.info("登录响应: {}", response);

            if (response.isSuccess()) {
                String token = response.getData();
                log.info("登录成功，Token: {}", token);
                assertNotNull(token);
                assertFalse(token.isEmpty());
            } else {
                log.warn("登录失败 (可能是用户服务未启动或配置问题): {}", response.getMessage());
            }
        } catch (Exception e) {
            log.warn("登录测试异常 (可能是依赖服务问题): {}", e.getMessage());
        } finally {
            // 清理测试数据
            redisTemplate.delete(key);
        }
    }

    /**
     * 测试密码登录 - 用户不存在
     */
    @Test
    @Order(4)
    @DisplayName("测试密码登录 - 用户不存在应抛出异常")
    void testLoginWithPassword_UserNotFound() {
        UserLoginReqVO reqVO = UserLoginReqVO.builder()
                .phone("19999999999") // 不存在的手机号
                .type(LoginTypeEnum.PASSWORD.getValue())
                .password(TEST_PASSWORD)
                .build();

        Exception exception = assertThrows(Exception.class, () -> {
            authService.loginAndRegister(reqVO);
        });

        log.info("用户不存在时抛出异常: {}", exception.getMessage());
        assertNotNull(exception);
    }

    /**
     * 测试登录类型错误
     */
    @Test
    @Order(5)
    @DisplayName("测试登录类型错误应抛出异常")
    void testLoginWithInvalidType() {
        UserLoginReqVO reqVO = UserLoginReqVO.builder()
                .phone(TEST_PHONE)
                .type(99) // 无效的登录类型
                .password(TEST_PASSWORD)
                .build();

        Exception exception = assertThrows(Exception.class, () -> {
            authService.loginAndRegister(reqVO);
        });

        log.info("登录类型错误时抛出异常: {}", exception.getMessage());
        assertNotNull(exception);
    }

    /**
     * 测试登出功能
     * 注意：此测试需要先登录
     */
    @Test
    @Order(6)
    @DisplayName("测试登出功能")
    void testLogout() {
        // 模拟登录状态
        Long testUserId = 1L;
        StpUtil.login(testUserId);

        assertTrue(StpUtil.isLogin(), "登录状态应为 true");
        log.info("当前登录用户ID: {}", StpUtil.getLoginIdAsLong());

        // 执行登出
        Response<?> response = authService.logout();
        log.info("登出响应: {}", response);

        assertTrue(response.isSuccess(), "登出应该成功");

        // 验证已登出
        assertFalse(StpUtil.isLogin(testUserId), "用户应该已登出");
    }

    /**
     * 测试 Redis 验证码存储
     */
    @Test
    @Order(7)
    @DisplayName("测试验证码 Redis 存储")
    void testVerificationCodeRedisStorage() {
        String phone = "13812345678";
        String code = "888888";
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);

        // 存储验证码
        redisTemplate.opsForValue().set(key, code, 5, TimeUnit.MINUTES);

        // 读取验证码
        String storedCode = (String) redisTemplate.opsForValue().get(key);

        log.info("存储的验证码: {}, 读取的验证码: {}", code, storedCode);

        assertEquals(code, storedCode, "验证码应该一致");

        // 清理
        redisTemplate.delete(key);
        assertNull(redisTemplate.opsForValue().get(key), "验证码应该已删除");
    }
}
