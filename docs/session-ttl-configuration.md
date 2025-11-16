# Session有效期配置说明

## 配置机制

本项目使用 **Sa-Token** 作为认证框架，session有效期通过以下机制控制：

### 1. 配置文件位置
- 主配置：`ruoyi-admin/src/main/resources/application.yml`
- Sa-Token配置：`ruoyi-common/ruoyi-common-satoken/src/main/resources/common-satoken.yml`

### 2. 数据库控制
session有效期主要通过 `sys_client` 表中的两个字段控制：

| 字段名 | 类型 | 说明 | 默认值 |
|--------|------|------|--------|
| `active_timeout` | int(11) | token活跃超时时间（秒）| 1800 (30分钟) |
| `timeout` | int(11) | token固定超时时间（秒）| 604800 (7天) |

### 3. 认证流程
在密码认证策略中（`PasswordAuthStrategy.java`）：
```java
// 自定义分配 不同用户体系 不同 token 授权时间
model.setTimeout(client.getTimeout());        // 固定超时时间
model.setActiveTimeout(client.getActiveTimeout()); // 活跃超时时间
```

## 设置Session有效期为一周

### 方法一：直接修改数据库（推荐）

执行SQL脚本：
```sql
-- 更新PC端客户端配置
UPDATE sys_client 
SET timeout = 604800, update_time = NOW()
WHERE client_key = 'pc';

-- 更新APP端客户端配置  
UPDATE sys_client 
SET timeout = 604800, update_time = NOW()
WHERE client_key = 'app';
```

### 方法二：通过管理界面

1. 登录系统管理后台
2. 进入"系统管理" -> "客户端管理"
3. 编辑对应的客户端配置
4. 设置"token固定超时时间"为 `604800`（秒）

### 方法三：代码层面配置

如果需要全局修改默认值，可以在初始化SQL脚本中修改：

```sql
INSERT INTO sys_client VALUES (
    1, 'e5cd7e4891bf95d1d19206ce24a7b32e', 'pc', 'pc123', 
    'password,social', 'pc', 1800, 604800, 0, 0, 103, 1, NOW(), 1, NOW()
);
```

## 时间换算参考

| 时间 | 秒数 |
|------|------|
| 30分钟 | 1800 |
| 1小时 | 3600 |
| 1天 | 86400 |
| 3天 | 259200 |
| 7天 | 604800 |
| 30天 | 2592000 |

## 注意事项

1. **活跃超时 vs 固定超时**：
   - `active_timeout`：用户在活跃状态下，token的有效期
   - `timeout`：token的绝对有效期，超过此时间无论是否活跃都会过期

2. **安全建议**：
   - 生产环境建议不要设置过长的有效期
   - 可以根据不同设备类型设置不同的有效期
   - 敏感操作建议重新验证身份

3. **多租户支持**：
   - 每个租户可以独立配置客户端
   - 支持为不同业务场景设置不同的token有效期

## 验证配置

更新配置后，可以通过以下方式验证：

1. 登录系统获取token
2. 检查返回的 `expireIn` 字段值
3. 或者直接查询数据库：
```sql
SELECT client_key, timeout, active_timeout FROM sys_client;
```