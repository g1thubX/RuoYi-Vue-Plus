# Session有效期设置为一周 - 快速操作指南

## 🎯 目标
将系统用户的session有效期设置为一周（7天）

## ⚡ 快速操作

### 1. 执行更新脚本
```bash
# 在数据库中执行以下SQL脚本
mysql -u用户名 -p数据库名 < script/sql/update/update_session_ttl_1w.sql
```

### 2. 验证配置
```bash
# 执行验证脚本检查结果
mysql -u用户名 -p数据库名 < script/sql/update/verify_session_ttl.sql
```

## 📋 当前配置状态

根据项目初始化脚本分析，**系统默认配置已经是7天**：

| 客户端 | Client Key | 设备类型 | 当前有效期 | 状态 |
|--------|------------|----------|------------|------|
| PC端 | pc | pc | 604800秒 (7天) | ✅ 已配置 |
| APP端 | app | android | 604800秒 (7天) | ✅ 已配置 |

## 🔧 配置原理

### 核心文件
- **认证逻辑**: `ruoyi-admin/src/main/java/org/dromara/web/service/impl/PasswordAuthStrategy.java`
- **数据库表**: `sys_client`
- **配置文件**: `ruoyi-admin/src/main/resources/application.yml`

### 关键字段
```sql
-- sys_client表中的关键字段
active_timeout  -- 活跃超时时间 (默认: 1800秒 = 30分钟)
timeout         -- 固定超时时间 (默认: 604800秒 = 7天)
```

### 认证流程
1. 用户登录时，系统从`sys_client`表读取配置
2. 根据`client_key`匹配对应的超时设置
3. 应用到Sa-Token的session管理中

## 🛠️ 手动修改方法

如果需要手动调整，可以通过以下方式：

### 方法一：直接修改数据库
```sql
-- 修改PC端为7天
UPDATE sys_client SET timeout = 604800 WHERE client_key = 'pc';

-- 修改APP端为7天  
UPDATE sys_client SET timeout = 604800 WHERE client_key = 'app';
```

### 方法二：通过管理界面
1. 登录系统管理后台
2. 进入"系统管理" → "客户端管理"
3. 编辑对应客户端
4. 设置"token固定超时时间"为 `604800`

## 📊 时间换算表

| 时间段 | 秒数 | 推荐场景 |
|--------|------|----------|
| 30分钟 | 1800 | 高安全要求 |
| 2小时 | 7200 | 普通办公 |
| 1天 | 86400 | 一般应用 |
| **7天** | **604800** | **推荐配置** |
| 30天 | 2592000 | 长期登录 |

## ⚠️ 注意事项

1. **安全性**: 7天有效期在便利性和安全性之间取得平衡
2. **多设备**: PC端和APP端可以设置不同的有效期
3. **强制下线**: 修改配置后已登录用户需要重新登录才能生效
4. **租户隔离**: 多租户环境下每个租户独立配置

## ✅ 验证清单

- [ ] 执行更新脚本
- [ ] 运行验证脚本
- [ ] 测试登录功能
- [ ] 检查token有效期
- [ ] 确认不同设备配置

## 📞 技术支持

如需进一步配置或有疑问，请参考：
- 详细文档: `docs/session-ttl-configuration.md`
- Sa-Token官方文档: https://sa-token.cc/