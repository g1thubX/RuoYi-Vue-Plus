# Active Timeout 完整使用指南

## 📋 快速参考

### Active Timeout 重新计算时机
- **每次API请求** - 调用需要认证的接口时
- **登录状态检查** - 调用 `StpUtil.checkLogin()` 时
- **用户信息获取** - 调用 `StpUtil.getLoginId()` 等方法时
- **Token验证** - 每次token验证通过后

### 查看用户 Active Timeout 的方法

#### 1. API接口方式（推荐）
```bash
# 获取当前用户token信息
GET /api/token-timeout/current

# 获取指定token信息  
GET /api/token-timeout/token/{token}

# 获取会话状态
GET /api/token-timeout/session-status

# 获取会话倒计时（前端轮询用）
GET /api/token-timeout/countdown
```

#### 2. Java代码方式
```java
// 获取当前用户活跃超时剩余时间（秒）
long activeTimeout = StpUtil.getTokenActiveTimeout();

// 获取指定token的活跃超时时间
long activeTimeout = StpUtil.stpLogic.getTokenActiveTimeoutByToken(tokenValue);

// 使用工具类获取完整信息
TokenTimeoutInfo info = tokenTimeoutUtils.getCurrentUserTokenInfo();
```

#### 3. SQL查询方式
```bash
# 执行SQL脚本查看配置
mysql -u用户名 -p数据库名 < script/sql/query_active_timeout.sql
```

#### 4. Redis直接查询
```bash
# 查看所有在线token
redis-cli keys "online_tokens:*"

# 查看特定token信息
redis-cli get "online_tokens:TOKEN_VALUE"
```

## 🎯 实际应用场景

### 1. 前端会话监控
```javascript
// 定时检查会话状态
setInterval(async () => {
    try {
        const response = await fetch('/api/token-timeout/session-status');
        const data = await response.json();
        
        if (data.data.needWarning) {
            showSessionWarning(data.data.warningMessage);
        }
        
        if (!data.data.isValid) {
            redirectToLogin();
        }
        
    } catch (error) {
        console.error('会话状态检查失败:', error);
    }
}, 30000); // 每30秒检查一次
```

### 2. 会话倒计时显示
```javascript
// 获取会话倒计时
async function updateSessionCountdown() {
    try {
        const response = await fetch('/api/token-timeout/countdown');
        const data = await response.json();
        
        if (data.data.isActive) {
            document.getElementById('active-timeout').textContent = 
                data.data.activeTimeoutFormatted;
            document.getElementById('timeout').textContent = 
                data.data.timeoutFormatted;
        } else {
            showLoginModal();
        }
        
    } catch (error) {
        console.error('获取倒计时失败:', error);
    }
}

// 每分钟更新一次
setInterval(updateSessionCountdown, 60000);
```

### 3. 管理员监控在线用户
```javascript
// 获取即将过期的用户
async function getExpiringUsers() {
    try {
        const response = await fetch('/api/token-timeout/expiring/inactive?seconds=300');
        const data = await response.json();
        
        if (data.data && data.data.length > 0) {
            console.warn('即将因不活跃而过期的用户:', data.data);
            // 可以发送通知给管理员
        }
        
    } catch (error) {
        console.error('获取过期用户列表失败:', error);
    }
}
```

## 🔧 配置管理

### 修改 Active Timeout 配置
```sql
-- 修改PC端活跃超时为1小时
UPDATE sys_client 
SET active_timeout = 3600 
WHERE client_key = 'pc';

-- 修改APP端活跃超时为30分钟
UPDATE sys_client 
SET active_timeout = 1800 
WHERE client_key = 'app';
```

### 配置建议
| 场景 | Active Timeout | Timeout | 说明 |
|------|----------------|---------|------|
| 办公系统 | 1800秒 (30分钟) | 604800秒 (7天) | 平衡安全与便利 |
| 高安全系统 | 900秒 (15分钟) | 28800秒 (8小时) | 敏感操作场景 |
| 内部系统 | 3600秒 (1小时) | 2592000秒 (30天) | 高便利性场景 |
| 移动应用 | 7200秒 (2小时) | 604800秒 (7天) | 考虑移动网络特性 |

## 📊 监控和告警

### 1. 系统级监控
```java
@Component
public class SessionMonitor {
    
    @Scheduled(fixedRate = 300000) // 每5分钟检查一次
    public void monitorSessions() {
        List<TokenTimeoutInfo> expiringSoon = 
            tokenTimeoutUtils.getExpiringByInactiveTokens(300);
        
        if (!expiringSoon.isEmpty()) {
            log.warn("发现{}个即将过期的会话", expiringSoon.size());
            // 发送告警通知
        }
    }
}
```

### 2. 统计报告
```bash
# 获取Token统计信息
curl -X GET "http://localhost:8080/api/token-timeout/statistics" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

### 3. 日志分析
```bash
# 查看用户登录日志
grep "user doLogin" /var/log/ruoyi/sys-console.log

# 查看用户登出日志
grep "user doLogout\|user doKickout" /var/log/ruoyi/sys-console.log
```

## 🚨 故障排查

### 常见问题及解决方案

#### 1. 用户频繁掉线
**症状**: 用户操作过程中频繁被要求重新登录
**原因**: `active_timeout` 设置过短
**解决**: 
```sql
-- 检查当前配置
SELECT client_key, active_timeout FROM sys_client;

-- 调整为合理值
UPDATE sys_client SET active_timeout = 1800 WHERE client_key = 'pc';
```

#### 2. 活跃超时不生效
**症状**: 用户不操作时token不会过期
**原因**: Sa-Token配置问题
**解决**: 检查 `common-satoken.yml` 中的配置：
```yaml
sa-token:
  dynamic-active-timeout: true  # 确保为true
```

#### 3. 多设备登录冲突
**症状**: 新设备登录导致旧设备被踢下线
**原因**: `is-concurrent` 或 `is-share` 配置问题
**解决**: 在 `application.yml` 中调整：
```yaml
sa-token:
  is-concurrent: true  # 允许并发登录
  is-share: false      # 不同设备使用不同token
```

## 📝 最佳实践

### 1. 前端实现建议
- 使用渐进式提醒（倒计时、警告、强制登出）
- 在用户操作时自动续期（调用API即可）
- 重要操作前检查会话状态
- 提供手动续期按钮

### 2. 后端实现建议
- 合理设置超时时间，平衡安全与便利
- 实现会话监控和告警机制
- 记录详细的登录/登出日志
- 提供管理员查看和管理会话的接口

### 3. 安全建议
- 敏感操作要求重新验证身份
- 定期清理过期的会话数据
- 监控异常的登录行为
- 实现会话固定攻击防护

## 📚 相关文档

- [Session有效期配置说明](./session-ttl-configuration.md)
- [Session有效期设置为一周 - 快速操作指南](./session-ttl-quick-guide.md)
- [Sa-Token官方文档](https://sa-token.cc/)
- [Redis配置最佳实践](./redis-best-practices.md)

---

## 🎉 总结

通过本指南，您应该已经掌握了：

1. ✅ `active_timeout` 的重新计算机制
2. ✅ 查看用户 `active_timeout` 的多种方法
3. ✅ 实际应用场景的代码实现
4. ✅ 配置管理和故障排查方法
5. ✅ 监控告警和最佳实践建议

现在您可以有效地管理和监控用户的会话状态，确保系统在安全性和用户体验之间达到最佳平衡！