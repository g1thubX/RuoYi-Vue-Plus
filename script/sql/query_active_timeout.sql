-- 查看用户 Active Timeout 详细信息脚本
-- 用于分析和管理用户的session活跃超时时间

-- 1. 查看当前在线用户的token信息（通过Redis模拟）
-- 注意：实际数据存储在Redis中，这里提供查询思路

SELECT 
    '=== 用户Session超时信息查询 ===' as info;

-- 2. 查看客户端配置（影响active_timeout的源头配置）
SELECT 
    '=== 客户端Active Timeout配置 ===' as section;

SELECT 
    id,
    client_id,
    client_key,
    device_type,
    active_timeout as configured_active_timeout,
    timeout as configured_timeout,
    CASE 
        WHEN active_timeout = -1 THEN '永不过期'
        WHEN active_timeout = 0 THEN '已禁用'
        ELSE CONCAT(active_timeout, ' 秒 (', 
               CASE 
                   WHEN active_timeout < 60 THEN CONCAT(active_timeout, ' 秒')
                   WHEN active_timeout < 3600 THEN CONCAT(active_timeout/60, ' 分钟')
                   WHEN active_timeout < 86400 THEN CONCAT(active_timeout/3600, ' 小时')
                   ELSE CONCAT(active_timeout/86400, ' 天')
               END, ')')
    END as active_timeout_desc,
    CASE 
        WHEN timeout = -1 THEN '永不过期'
        WHEN timeout = 0 THEN '已禁用'
        ELSE CONCAT(timeout, ' 秒 (', 
               CASE 
                   WHEN timeout < 60 THEN CONCAT(timeout, ' 秒')
                   WHEN timeout < 3600 THEN CONCAT(timeout/60, ' 分钟')
                   WHEN timeout < 86400 THEN CONCAT(timeout/3600, ' 小时')
                   ELSE CONCAT(timeout/86400, ' 天')
               END, ')')
    END as timeout_desc,
    status,
    update_time
FROM sys_client 
ORDER BY id;

-- 3. 查看活跃超时配置分布统计
SELECT 
    '=== Active Timeout 配置分布 ===' as section;

SELECT 
    active_timeout,
    COUNT(*) as client_count,
    CASE 
        WHEN active_timeout = -1 THEN '永不过期'
        WHEN active_timeout = 0 THEN '已禁用'
        WHEN active_timeout <= 300 THEN '5分钟以内'
        WHEN active_timeout <= 900 THEN '15分钟以内'
        WHEN active_timeout <= 1800 THEN '30分钟以内'
        WHEN active_timeout <= 3600 THEN '1小时以内'
        WHEN active_timeout <= 7200 THEN '2小时以内'
        WHEN active_timeout <= 14400 THEN '4小时以内'
        ELSE '超过4小时'
    END as timeout_category
FROM sys_client 
GROUP BY active_timeout 
ORDER BY active_timeout;

-- 4. 查看推荐配置对比
SELECT 
    '=== 推荐配置对比 ===' as section;

SELECT 
    '推荐配置' as config_type,
    '1800秒 (30分钟)' as active_timeout,
    '604800秒 (7天)' as timeout,
    '适合大多数办公场景' as description
UNION ALL
SELECT 
    '高安全配置' as config_type,
    '900秒 (15分钟)' as active_timeout,
    '28800秒 (8小时)' as timeout,
    '适合敏感系统' as description
UNION ALL
SELECT 
    '便捷配置' as config_type,
    '3600秒 (1小时)' as active_timeout,
    '2592000秒 (30天)' as timeout,
    '适合内部系统' as description
UNION ALL
SELECT 
    '当前PC配置' as config_type,
    CAST((SELECT active_timeout FROM sys_client WHERE client_key = 'pc') AS CHAR) as active_timeout,
    CAST((SELECT timeout FROM sys_client WHERE client_key = 'pc') AS CHAR) as timeout,
    '当前系统PC端配置' as description;

-- 5. 提供Redis查询命令示例
SELECT 
    '=== Redis查询命令示例 ===' as section;

SELECT 
    '查看所有在线token' as command,
    'redis-cli keys "online_tokens:*"' as redis_command
UNION ALL
SELECT 
    '查看特定token信息' as command,
    'redis-cli get "online_tokens:TOKEN_VALUE"' as redis_command
UNION ALL
SELECT 
    '监控Redis操作' as command,
    'redis-cli monitor' as redis_command
UNION ALL
SELECT 
    '查看Redis信息' as command,
    'redis-cli info memory' as redis_command;

-- 6. Java代码查询示例
SELECT 
    '=== Java代码查询示例 ===' as section;

SELECT 
    '获取当前用户活跃超时' as description,
    'StpUtil.getTokenActiveTimeout()' as java_code
UNION ALL
SELECT 
    '获取指定token活跃超时' as description,
    'StpUtil.stpLogic.getTokenActiveTimeoutByToken(token)' as java_code
UNION ALL
SELECT 
    '获取当前用户固定超时' as description,
    'StpUtil.getTokenTimeout()' as java_code
UNION ALL
SELECT 
    '检查token是否有效' as description,
    'StpUtil.stpLogic.isLoginByToken(token)' as java_code;

-- 7. 常见问题排查
SELECT 
    '=== 常见问题排查 ===' as section;

SELECT 
    '用户频繁掉线' as problem,
    '检查active_timeout是否过短，建议设置为1800秒以上' as solution
UNION ALL
SELECT 
    'token不过期' as problem,
    '检查timeout是否设置为-1（永不过期）' as solution
UNION ALL
SELECT 
    '活跃超时不生效' as problem,
    '检查Sa-Token配置中dynamic-active-timeout是否为true' as solution
UNION ALL
SELECT 
    '多设备登录冲突' as problem,
    '检查is-concurrent和is-share配置' as solution;