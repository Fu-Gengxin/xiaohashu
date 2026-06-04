# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Xiaohashu (小哈书) is a microservices-based social content sharing platform inspired by Xiaohongshu (Little Red Book), built with Spring Cloud Alibaba ecosystem.

**Tech Stack:**
- Java 17
- Spring Boot 3.0.2
- Spring Cloud Alibaba 2022.0.0.0
- Nacos (service discovery & config center)
- Spring Cloud Gateway
- Sa-Token (authentication & authorization)
- MySQL 8.0, Redis
- MinIO / Aliyun OSS
- MyBatis

## Build & Run Commands

**Build entire project:**
```bash
mvn clean install -DskipTests
```

**Build specific module:**
```bash
cd xiaohashu-auth
mvn clean package -DskipTests
```

**Run tests for a module:**
```bash
cd xiaohashu-auth
mvn test
```

**Run specific test class:**
```bash
mvn test -Dtest=RedisTests
```

**Generate MyBatis code (if configured):**
```bash
mvn mybatis-generator:generate
```

## Service Startup Order

1. **Infrastructure:** Start Nacos (port 8848), Redis (port 6379), MySQL
2. **Base services:** `xiaohashu-distributed-id-generator`
3. **Core services:** `xiaohashu-user`, `xiaohashu-auth` (port 8080)
4. **Business services:** `xiaohashu-note`, `xiaohashu-oss`, `xiaohashu-kv`
5. **Gateway:** `xiaohashu-gateway` (port 8000) - start last

Each service's main class is typically named `Xiaohashu{Module}Application.java` or `Xiaohashu{Module}BizApplication.java`.

## Architecture Patterns

### Module Structure

Each business module follows a two-tier structure:
- `{module}-api`: Feign client interfaces, DTOs (request/response), constants - consumed by other services
- `{module}-biz`: Business logic implementation, controllers, services, mappers, domain models

Example: `xiaohashu-user` contains `xiaohashu-user-api` and `xiaohashu-user-biz`.

### RPC Communication

Services communicate via OpenFeign. Pattern:
1. Define `@FeignClient` interface in `-api` module (e.g., `UserFeignApi`)
2. Consuming service creates RPC wrapper in `rpc/` package (e.g., `UserRpcService`)
3. RPC wrapper handles `Response<T>` unwrapping and error handling

### Authentication Flow

**Token Issuance (xiaohashu-auth):**
- User logs in via `/auth/login` (verification code or password)
- Auth service validates credentials, calls user service via RPC
- Sa-Token generates token: `StpUtil.login(userId)`
- Token returned to client

**Token Validation (xiaohashu-gateway):**
- All requests pass through gateway first
- Sa-Token filter validates token via `StpUtil.checkLogin()`
- Whitelist: `/auth/login`, `/auth/verification/code/send`
- Gateway extracts `userId` from Sa-Token session and adds to request header

**User Context Propagation:**
- Gateway filter `AddUserId2HeaderFilter` adds `userId` to HTTP header
- Downstream services use `HeaderUserId2ContextFilter` to populate `LoginUserContextHolder`
- Business logic retrieves current user: `LoginUserContextHolder.getUserId()`
- Uses `TransmittableThreadLocal` for async thread safety

### Configuration Management

- Each service has `bootstrap.yml` pointing to Nacos config center
- Nacos namespace: `xiaohashu`, group: `DEFAULT_GROUP`
- Config format: `{spring.application.name}-{profile}.yaml`
- Environment profiles: `dev`, `prod` (set via `spring.profiles.active`)

## Framework Components (xiaoha-framework)

**xiaoha-common:**
- `Response<T>`: Unified API response wrapper
- `BizException`: Business exception with error codes
- Custom validators: `@PhoneNumber`
- Enums: `DeletedEnum`, `StatusEnum`
- Constants: `GlobalConstants`, `DateConstants`

**xiaoha-spring-boot-starter-biz-operationlog:**
- `@ApiOperationLog`: AOP annotation for logging API operations
- Auto-configured via Spring Boot starter

**xiaoha-spring-boot-starter-biz-context:**
- `LoginUserContextHolder`: ThreadLocal holder for current user ID
- `HeaderUserId2ContextFilter`: Extracts userId from header to context
- `FeignRequestInterceptor`: Propagates userId in Feign calls

**xiaoha-spring-boot-starter-jackson:**
- Custom Jackson serialization configuration

## Key Conventions

**Package Structure:**
```
com.quanxiaoha.xiaohashu.{module}.biz/
├── controller/       # REST endpoints
├── service/          # Business logic
│   └── impl/
├── rpc/              # Feign client wrappers
├── domain/           # Domain entities
├── model/
│   └── vo/           # View objects (request/response)
├── enums/            # Module-specific enums
├── config/           # Spring configurations
└── exception/        # Exception handlers
```

**Naming:**
- Request VOs: `{Action}{Entity}ReqVO`
- Response VOs: `{Action}{Entity}RspVO`
- DTOs (for RPC): `{Action}{Entity}ReqDTO` / `RspDTO`
- Services: `{Entity}Service` / `{Entity}ServiceImpl`

**Error Handling:**
- Use `BizException` for business errors
- Each module has `GlobalExceptionHandler` with `@RestControllerAdvice`
- Return `Response.fail()` with error code and message

**Database:**
- Use Druid connection pool
- MyBatis for ORM
- Entity fields: `isDeleted` (0/1), `status` (0/1), `createTime`, `updateTime`

## Common Pitfalls

- **Nacos dependency:** Services won't start without Nacos running and properly configured
- **Redis for Sa-Token:** Auth requires Redis for token storage
- **Service discovery:** Ensure service names in `@FeignClient` match Nacos registration
- **User context:** Always use `LoginUserContextHolder.getUserId()` in downstream services, never parse tokens directly
- **Thread safety:** Use `TransmittableThreadLocal` when passing context to async threads
- **Gateway routing:** New services need routes configured in gateway's Nacos config

## Testing

Tests are located in `src/test/java` with naming pattern `*Tests.java`. Common test types:
- Integration tests: `{Module}IntegrationTests`
- Service tests: `{Service}Tests`
- Component tests: `RedisTests`, `DruidTests`

Use `@SpringBootTest` for integration tests requiring full application context.
