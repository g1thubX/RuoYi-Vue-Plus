-- 验证Session有效期配置脚本
-- 用于检查系统用户的session有效期是否正确设置为一周

-- 1. 查看当前所有客户端的配置
SELECT 
    '=== 当前客户端配置 ===' as info;

SELECT 
    id,
    client_id,
    client_key,
    device_type,
    CONCAT(CAST(active_timeout AS CHAR), ' 秒 (', 
           CASE 
               WHEN active_timeout < 60 THEN CONCAT(active_timeout, ' 秒')
               WHEN active_timeout < 3600 THEN CONCAT(active_timeout/60, ' 分钟')
               WHEN active_timeout < 86400 THEN CONCAT(active_timeout/3600, ' 小时')
               ELSE CONCAT(active_timeout/86400, ' 天')
           END, ')') as active_timeout_desc,
    CONCAT(CAST(timeout AS CHAR), ' 秒 (', 
           CASE 
               WHEN timeout < 60 THEN CONCAT(timeout, ' 秒')
               WHEN timeout < 3600 THEN CONCAT(timeout/60, ' 分钟')
               WHEN timeout < 86400 THEN CONCAT(timeout/3600, ' 小时')
               ELSE CONCAT(timeout/86400, ' 天')
           END, ')') as timeout_desc,
    status,
    create_time,
    update_time
FROM sys_client 
ORDER BY id;

-- 2. 检查是否有一周配置（604800秒）
SELECT 
    '=== 一周配置检查 ===' as info;

SELECT 
    COUNT(*) as total_clients,
    SUM(CASE WHEN timeout = 604800 THEN 1 ELSE 0 END) as clients_with_7_days,
    SUM(CASE WHEN timeout != 604800 THEN 1 ELSE 0 END) as clients_not_7_days,
    CASE 
        WHEN COUNT(*) = SUM(CASE WHEN timeout = 604800 THEN 1 ELSE 0 END) 
        THEN '✅ 所有客户端都已配置为7天有效期'
        ELSE '❌ 存在未配置为7天有效期的客户端'
    END as status_check
FROM sys_client;

-- 3. 显示需要更新的客户端（如果有的话）
SELECT 
    '=== 需要更新的客户端 ===' as info;

SELECT 
    client_key,
    device_type,
    timeout,
    CONCAT('需要更新为 604800 秒 (7天)') as action_needed
FROM sys_client 
WHERE timeout != 604800;

-- 4. 显示生效的客户端配置
SELECT 
    '=== 已生效的7天配置 ===' as info;

SELECT 
    client_key,
    device_type,
    '✅ 已配置为7天有效期' as status
FROM sys_client 
WHERE timeout = 604800;