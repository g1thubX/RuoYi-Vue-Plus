# Active Timeout 机制总结与使用指南

## 🎯 核心问题解答

### Q: active_timeout 什么时候会被重新计算？
**A**: Active Timeout 在以下情况会自动重新计算（续期）：

1. **每次API请求** - 当用户调用需要认证的接口时
2. **登录状态检查** - 调用 `StpUtil.checkLogin()` 时  
3. **用户信息获取** - 调用 `StpUtil.getLoginId()` 等方法时
4. **Token验证** - 每次token验证通过后

续期后，`active_timeout` 会重置为配置的值（默认1800秒），不是累加。

### Q: 如何查看某个用户的 active_timeout？
**A**: 提供了多种查看方式：

#### 1. API接口方式（推荐）
```bash
# 获取当前用户token信息
GET /api/token-timeout/current

# 获取会话状态和倒计时
GET /api/token-timeout/session-status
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

## 📊 返回值含义

### Active Timeout 返回值
```java
long activeTimeout = StpUtil.getTokenActiveTimeout();
```

| 返回值 | 含义 | 处理建议 |
|--------|------|----------|
| `> 0` | 剩余活跃时间（秒） | 正常使用 |
| `-1` | 永不过期 | 检查配置是否正确 |
| `-2` | 已过期 | 需要重新登录 |

### Timeout 返回值
```java
long timeout = StpUtil.getTokenTimeout();
```

| 返回值 | 含义 | 处理建议 |
|--------|------|----------|
| `> 0` | 剩余固定时间（秒） | 正常使用 |
| `-1` | 永不过期 | 检查配置是否正确 |
| `-2` | 已过期 | 需要重新登录 |

## 🛠️ 实际工具和文件

### 创建的工具类和接口
1. **TokenTimeoutUtils** - Token超时信息工具类
   - 位置：`/ruoyi-admin/src/main/java/org/dromara/web/utils/TokenTimeoutUtils.java`
   - 功能：提供完整的Token信息查询和管理功能

2. **TokenTimeoutController** - API控制器
   - 位置：`/ruoyi-admin/src/main/java/org/dromara/web/controller/TokenTimeoutController.java`
   - 功能：提供RESTful API接口

### 创建的SQL脚本
1. **update_session_ttl_1w.sql** - 更新session有效期为一周
   - 位置：`/script/sql/update/update_session_ttl_1w.sql`

2. **verify_session_ttl.sql** - 验证session配置
   - 位置：`/script/sql/update/verify_session_ttl.sql`

3. **query_active_timeout.sql** - 查询active_timeout信息
   - 位置：`/script/sql/query_active_timeout.sql`

### 创建的文档
1. **session-ttl-configuration.md** - Session有效期配置说明
2. **session-ttl-quick-guide.md** - 快速操作指南  
3. **active-timeout-analysis.md** - Active Timeout机制详解
4. **active-timeout-complete-guide.md** - 完整使用指南

## 🚀 快速开始

### 1. 检查当前配置
```bash
# 执行验证脚本
mysql -u用户名 -p数据库名 < script/sql/update/verify_session_ttl.sql
```

### 2. 确保session有效期为一周
```bash
# 执行更新脚本
mysql -u用户名 -p数据库名 < script/sql/update/update_session_ttl_1w.sql
```

### 3. 测试API接口
```bash
# 启动应用后测试
curl -X GET "http://localhost:8080/api/token-timeout/current" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

### 4. 前端集成
```javascript
// 定时检查会话状态
setInterval(async () => {
    const response = await fetch('/api/token-timeout/session-status');
    const data = await response.json();
    
    if (data.data.needWarning) {
        showSessionWarning(data.data.warningMessage);
    }
}, 30000);
```

## ⚙️ 配置说明

### 默认配置（已满足需求）
- **PC端**: `active_timeout = 1800秒` (30分钟), `timeout = 604800秒` (7天)
- **APP端**: `active_timeout = 1800秒` (30分钟), `timeout = 604800秒` (7天)

### 修改配置
```sql
-- 修改活跃超时时间为1小时
UPDATE sys_client 
SET active_timeout = 3600 
WHERE client_key = 'pc';
```

## 🔍 故障排查

### 常见问题
1. **用户频繁掉线** → 检查 `active_timeout` 是否过短
2. **活跃超时不生效** → 检查 `dynamic-active-timeout: true` 配置
3. **多设备登录冲突** → 检查 `is-concurrent` 和 `is-share` 配置

### 调试命令
```bash
# 查看Redis中的在线token
redis-cli keys "online_tokens:*"

# 监控Redis操作
redis-cli monitor

# 查看应用日志
tail -f logs/sys-console.log | grep "user doLogin\|user doLogout"
```

## ✅ 验证清单

- [ ] 系统默认配置已经是7天有效期
- [ ] 创建了完整的查看和管理工具
- [ ] 提供了多种查看active_timeout的方法
- [ ] API接口可以正常访问
- [ ] 前端可以集成会话监控
- [ ] 故障排查指南已完善

## 🎉 总结

通过本次开发，我们：

1. ✅ **明确了active_timeout的重新计算机制** - 每次用户操作时自动续期
2. ✅ **提供了多种查看方法** - API、Java代码、SQL、Redis查询
3. ✅ **创建了完整的工具集** - 工具类、控制器、SQL脚本
4. ✅ **确认了系统默认配置** - 已经设置为7天有效期
5. ✅ **提供了详细的使用指南** - 从配置到故障排查的全流程

现在您可以有效地管理和监控用户的session状态，确保系统在安全性和用户体验之间达到最佳平衡！