-- 更新系统用户session有效期为一周
-- 将所有客户端的token固定超时时间设置为7天（604800秒）

-- 更新PC端客户端配置
UPDATE sys_client 
SET timeout = 604800, 
    active_timeout = 1800,
    update_time = NOW()
WHERE client_key = 'pc';

-- 更新APP端客户端配置  
UPDATE sys_client 
SET timeout = 604800, 
    active_timeout = 1800,
    update_time = NOW()
WHERE client_key = 'app';

-- 如果有其他客户端，也统一更新为7天有效期
UPDATE sys_client 
SET timeout = 604800, 
    update_time = NOW()
WHERE timeout != 604800;

-- 查询确认更新结果
SELECT 
    client_id,
    client_key,
    device_type,
    active_timeout,
    timeout,
    status,
    update_time
FROM sys_client 
ORDER BY id;