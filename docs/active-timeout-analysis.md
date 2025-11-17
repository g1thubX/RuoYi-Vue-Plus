# Active Timeout 机制详解与查看方法

## 🔍 Active Timeout 机制分析

### 1. 什么是 Active Timeout？

`active_timeout` 是 **token活跃超时时间**，它与 `timeout`（固定超时时间）的区别：

| 超时类型 | 说明 | 默认值 | 重新计算时机 |
|----------|------|--------|--------------|
| `active_timeout` | 用户活跃状态下的token有效期 | 1800秒 (30分钟) | 每次用户操作时自动续期 |
| `timeout` | token的绝对有效期 | 604800秒 (7天) | 登录时固定，不会改变 |

### 2. Active Timeout 重新计算机制

#### 🔄 自动续期触发条件
Sa-Token会在以下情况自动续期 `active_timeout`：

1. **每次API请求** - 当用户调用需要认证的接口时
2. **手动检查登录状态** - 调用 `StpUtil.checkLogin()` 时
3. **获取用户信息** - 调用 `StpUtil.getLoginId()` 等方法时
4. **Token验证** - 每次token验证通过后

#### 📍 续期逻辑位置
```java
// 在 Sa-Token 框架内部，每次验证成功后会自动调用
StpUtil.stpLogic.renewTimeout(tokenValue); 
```

#### ⏰ 续期时间
- 续期后，`active_timeout` 会重置为配置的值（默认1800秒）
- 不是累加，而是重新计算

### 3. 查看用户的 Active Timeout

#### 方法一：通过Sa-Token API（推荐）

```java
// 获取当前用户的活跃超时时间（剩余秒数）
long activeTimeout = StpUtil.getTokenActiveTimeout();

// 获取指定token的活跃超时时间
long activeTimeout = StpUtil.stpLogic.getTokenActiveTimeoutByToken(tokenValue);

// 获取当前用户的固定超时时间（剩余秒数）
long timeout = StpUtil.getTokenTimeout();

// 获取指定token的固定超时时间
long timeout = StpUtil.stpLogic.getTokenTimeoutByToken(tokenValue);
```

#### 方法二：通过在线用户监控接口

访问系统管理后台：`/monitor/online/list`

返回的数据中会包含超时信息，但需要额外处理。

#### 方法三：直接查询Redis

```sql
-- 查看在线用户的token信息
SELECT * FROM redis WHERE key LIKE 'online_tokens:%';
```

#### 方法四：自定义查询接口

```java
@RestController
@RequestMapping("/api/token-info")
public class TokenInfoController {
    
    @GetMapping("/current")
    public R<Map<String, Object>> getCurrentTokenInfo() {
        Map<String, Object> info = new HashMap<>();
        info.put("tokenValue", StpUtil.getTokenValue());
        info.put("activeTimeout", StpUtil.getTokenActiveTimeout());
        info.put("timeout", StpUtil.getTokenTimeout());
        info.put("loginDevice", StpUtil.getLoginDevice());
        info.put("loginId", StpUtil.getLoginId());
        return R.ok(info);
    }
    
    @GetMapping("/by-token/{token}")
    public R<Map<String, Object>> getTokenInfo(@PathVariable String token) {
        Map<String, Object> info = new HashMap<>();
        info.put("tokenValue", token);
        info.put("activeTimeout", StpUtil.stpLogic.getTokenActiveTimeoutByToken(token));
        info.put("timeout", StpUtil.stpLogic.getTokenTimeoutByToken(token));
        info.put("isActive", StpUtil.stpLogic.isLoginByToken(token));
        return R.ok(info);
    }
}
```

### 4. 返回值说明

#### Active Timeout 返回值含义
```java
long activeTimeout = StpUtil.getTokenActiveTimeout();
```

| 返回值 | 含义 |
|--------|------|
| `> 0` | 剩余活跃时间（秒），例如 1800 表示还有30分钟 |
| `-1` | 永不过期 |
| `-2` | 已过期 |

#### Timeout 返回值含义
```java
long timeout = StpUtil.getTokenTimeout();
```

| 返回值 | 含义 |
|--------|------|
| `> 0` | 剩余固定时间（秒） |
| `-1` | 永不过期 |
| `-2` | 已过期 |

### 5. 实际应用示例

#### 监控用户会话状态
```java
@Component
public class SessionMonitor {
    
    @Scheduled(fixedRate = 60000) // 每分钟检查一次
    public void monitorSessions() {
        // 获取所有在线token
        List<String> tokens = StpUtil.searchTokenValue("", 0, -1, false);
        
        for (String token : tokens) {
            long activeTimeout = StpUtil.stpLogic.getTokenActiveTimeoutByToken(token);
            long timeout = StpUtil.stpLogic.getTokenTimeoutByToken(token);
            
            if (activeTimeout < 60) { // 活跃时间少于1分钟
                log.warn("Token {} 即将因不活跃而过期，剩余: {} 秒", token, activeTimeout);
            }
            
            if (timeout < 300) { // 固定时间少于5分钟
                log.warn("Token {} 即将达到绝对过期时间，剩余: {} 秒", token, timeout);
            }
        }
    }
}
```

#### 前端显示会话状态
```javascript
// 前端定时检查会话状态
setInterval(async () => {
    try {
        const response = await fetch('/api/token-info/current');
        const data = await response.json();
        
        const activeTimeout = data.data.activeTimeout;
        const timeout = data.data.timeout;
        
        if (activeTimeout < 300) { // 少于5分钟
            showWarning('会话即将过期，请保存工作');
        }
        
        if (timeout < 300) { // 少于5分钟
            showWarning('登录即将过期，请重新登录');
        }
        
    } catch (error) {
        console.error('检查会话状态失败:', error);
    }
}, 30000); // 每30秒检查一次
```

### 6. 配置调整

如果需要修改 `active_timeout` 的默认值：

```sql
-- 修改为1小时活跃超时
UPDATE sys_client 
SET active_timeout = 3600 
WHERE client_key = 'pc';
```

或者在初始化脚本中设置：
```sql
INSERT INTO sys_client VALUES (
    1, 'e5cd7e4891bf95d1d19206ce24a7b32e', 'pc', 'pc123', 
    'password,social', 'pc', 3600, 604800, 0, 0, 103, 1, NOW(), 1, NOW()
);
```

### 7. 注意事项

1. **性能考虑**：频繁查询 `active_timeout` 会增加Redis访问
2. **并发安全**：Sa-Token内部已处理并发续期问题
3. **网络延迟**：前端显示的时间可能有几秒误差
4. **时区问题**：所有时间都是基于服务器时区

### 8. 调试命令

```bash
# 查看Redis中的在线token
redis-cli keys "online_tokens:*"

# 查看特定token的详细信息
redis-cli get "online_tokens:your_token_value"

# 监控Redis操作
redis-cli monitor
```