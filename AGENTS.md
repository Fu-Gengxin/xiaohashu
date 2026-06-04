# Repository Guidelines

## 项目结构与模块组织
本仓库是 Maven 多模块微服务项目，根聚合在 `pom.xml`。

- 公共框架模块：`xiaoha-framework/*`
- 业务服务模块：`xiaohashu-auth`、`xiaohashu-gateway`、`xiaohashu-user`、`xiaohashu-note`、`xiaohashu-oss`、`xiaohashu-kv`、`xiaohashu-distributed-id-generator`
- 多数服务采用 `*-api`（Feign 接口、DTO、常量）+ `*-biz`（控制器、业务逻辑、持久层）结构
- 代码路径：`src/main/java`；测试路径：`src/test/java`；配置路径：`src/main/resources/config`
- 构建产物在 `target/`，运行日志在 `logs/`

## 构建、测试与本地开发命令
- `mvn clean install -DskipTests`  
  在仓库根目录构建全部模块。
- `mvn test -pl xiaohashu-auth -am`  
  仅测试指定服务及其依赖模块。
- `mvn spring-boot:run -pl xiaohashu-auth`  
  本地启动单个服务模块。
- `mvn spring-boot:run -pl xiaohashu-user/xiaohashu-user-biz -am`  
  启动嵌套 `-biz` 模块。
- `mvn mybatis-generator:generate -pl xiaohashu-user/xiaohashu-user-biz`  
  在已配置插件的模块中生成/更新 MyBatis 代码。

联调前请先启动 Nacos、Redis、MySQL。

## 代码风格与命名规范
- Java 17，UTF-8，4 空格缩进。
- 包名前缀统一使用 `com.quanxiaoha...`。
- 维持分层目录：`controller`、`service`、`service.impl`、`rpc`、`domain`、`config`、`exception`。
- 命名约定：请求/响应对象用 `*ReqVO`、`*RspVO`；RPC DTO 用 `*ReqDTO`、`*RspDTO`；实现类用 `*ServiceImpl`。
- 已使用 Lombok 的模块保持一致，不混用冲突风格。

## 测试指南
- 测试框架为 Spring Boot Test（JUnit 5，来自 `spring-boot-starter-test`）。
- 测试类命名为 `*Tests.java`，集成测试建议使用 `*IntegrationTests.java`。
- 测试文件应与对应模块同级维护（如 `xiaohashu-auth/src/test/java/...`）。
- 当前未设置全仓统一覆盖率阈值；新增功能需补充核心流程与异常分支测试。

## 提交与合并请求规范
当前工作区不包含 `.git` 历史元数据，无法核验既有提交风格。建议统一采用以下规范：

- 提交信息格式：`<module>: <动词开头的摘要>`，示例：`auth: add SMS code expiry validation`
- 每次提交聚焦单一模块或单一问题。
- PR 需说明：变更目的、影响模块、配置/数据结构变更、已执行的本地验证命令。
- 涉及接口变更时，附上关联 issue 与请求/响应示例。

## 安全与配置建议
- 禁止提交密钥、口令、Token 等敏感信息。
- 环境差异配置放在 Nacos 或 profile 文件（如 `application-dev.yml`、`application-prod.yml`）。
- 新增受保护接口时，同步更新网关路由与鉴权规则。
