# Xiaohashu (小哈书)

## 项目简介

**Xiaohashu (小哈书)** 是一个仿照小红书功能的微服务架构项目。基于 **Spring Cloud Alibaba** 生态构建，旨在提供一个高性能、可扩展的社交内容分享平台。

## 模块说明

项目采用 Maven 多模块结构：

| 模块名称 | 说明 | 端口 (默认) |
| :--- | :--- | :--- |
| `xiaoha-framework` | 基础设施层，包含通用的工具类、全局异常处理、日志切面、RPC 封装等。 | - |
| `xiaohashu-gateway` | **网关服务**。作为系统的统一入口，负责路由转发、鉴权认证、流量控制等。 | 8000 |
| `xiaohashu-auth` | **认证服务**。负责用户登录、注册、Token 颁发、验证码发送等。 | 8080 |
| `xiaohashu-user` | **用户服务**。管理用户信息、个人资料、关注/粉丝关系等。 | - |
| `xiaohashu-note` | **笔记服务**。核心业务服务，负责笔记的发布、展示、点赞、收藏等。 | - |
| `xiaohashu-oss` | **对象存储服务**。封装 MinIO / Aliyun OSS，负责图片、视频等文件的上传与管理。 | - |
| `xiaohashu-kv` | **KV 存储服务**。提供配置或简单的键值对数据存储能力。 | - |
| `xiaohashu-distributed-id-generator` | **分布式 ID 生成服务**。提供全局唯一的 ID 生成能力（如雪花算法）。 | - |

## 技术栈

*   **开发语言**: Java 17
*   **核心框架**: Spring Boot 3.0.2
*   **微服务架构**: Spring Cloud Alibaba 2022.0.0.0
*   **注册中心/配置中心**: Nacos
*   **网关**: Spring Cloud Gateway
*   **认证授权**: Sa-Token
*   **数据库**: MySQL 8.0
*   **缓存**: Redis
*   **对象存储**: MinIO / Aliyun OSS
*   **ORM**: Mybatis / Mybatis-Plus (推测)

## 登录认证逻辑分析

本项目采用 **网关统一鉴权 + 认证服务颁发 Token** 的模式。

### 1. 认证流程 (Authentication)

*   **入口**: 客户端请求 `xiaohashu-auth` 服务的 `/login` 接口（经由网关转发）。
*   **逻辑**: `AuthController` 接收请求，`AuthServiceImpl` 处理业务。
    *   **验证码登录**: 校验 Redis 中的验证码 -> RPC 调用 `xiaohashu-user` 注册/查询用户 -> 获取 `userId`。
    *   **密码登录**: RPC 调用 `xiaohashu-user` 获取用户信息 -> `PasswordEncoder` 比对密码 -> 获取 `userId`。
*   **Token 颁发**: 使用 **Sa-Token** 库 (`StpUtil.login(userId)`) 生成 Token (Bearer Token)。
*   **响应**: 返回 Token 给客户端。

### 2. 鉴权流程 (Authorization)

*   **统一拦截**: 所有请求首先到达 `xiaohashu-gateway`。
*   **Sa-Token 过滤器**: `SaTokenConfigure` 配置了全局过滤器。
    *   **白名单**: `/auth/login`, `/auth/verification/code/send` 等接口直接放行。
    *   **校验**: 其他接口调用 `StpUtil.checkLogin()` 验证 Token 有效性。如果 Token 无效或过期，抛出 `NotLoginException`。
*   **权限/角色检查**: 网关层面可进行粗粒度的权限校验（如代码中示例的 `/auth/logout` 需要 `app:note:publish` 权限）。

### 3. 用户信息透传

*   **过滤器**: `AddUserId2HeaderFilter` 在网关层运行。
*   **逻辑**: 从 Sa-Token session 中解析出 `userId`。
*   **透传**: 将 `userId` 放入 HTTP 请求头 (`header: userId`) 中转发给下游服务（如 `xiaohashu-note`）。
*   **下游使用**: 下游服务可以直接从 Header 中获取当前用户 ID，无需再次解析 Token，实现了无状态和解耦。

## 部署与启动

### 前置要求
确保本地或服务器已安装并启动以下中间件：
1.  **Nacos**: 服务注册与发现 (默认端口 8848)。
2.  **Redis**: 缓存与 Token 存储 (默认端口 6379)。
3.  **MySQL**: 业务数据存储。
4.  **MinIO** (可选): 如果配置了自建对象存储。

### 配置说明
*   **Nacos**: 需要在 Nacos 中导入相关服务的配置文件（具体配置需参考各模块 `bootstrap.yml` 中的 `namespace` 和 `group`）。
*   **数据库**: 初始化 SQL 脚本通常位于各模块的 `sql` 目录下（如有）。
*   **阿里云密钥**: 认证服务和对象存储服务都改为从环境变量读取，不要再把密钥写进 `application-dev.yml`。

### 本地环境变量
在 Windows PowerShell 中可以先临时设置当前会话变量：

```powershell
$env:ALIYUN_ACCESS_KEY_ID="your-access-key-id"
$env:ALIYUN_ACCESS_KEY_SECRET="your-access-key-secret"
$env:ALIYUN_OSS_ACCESS_KEY_ID="your-oss-access-key-id"
$env:ALIYUN_OSS_ACCESS_KEY_SECRET="your-oss-access-key-secret"
```

如果你只跑短信或只跑 OSS，可以只设置对应模块需要的变量。

### 启动顺序
1.  **基础设施**: 启动 Nacos, Redis, MySQL。
2.  **基础服务**: 启动 `xiaohashu-distributed-id-generator` (如果被其他服务强依赖)。
3.  **核心服务**: 启动 `xiaohashu-user`, `xiaohashu-auth`。
4.  **业务服务**: 启动 `xiaohashu-note`, `xiaohashu-oss`, `xiaohashu-kv` 等。
5.  **网关**: 最后启动 `xiaohashu-gateway`。

### 访问
*   网关地址: `http://localhost:8000`
*   示例 API: `http://localhost:8000/auth/login`
