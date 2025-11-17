package org.dromara.web.utils;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.constant.CacheConstants;
import org.dromara.common.core.domain.dto.UserOnlineDTO;
import org.dromara.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Token超时信息工具类
 * 用于查看和管理用户的active_timeout和timeout
 *
 * @author Lion Li
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TokenTimeoutUtils {

    /**
     * Token超时信息
     */
    @Data
    @NoArgsConstructor
    public static class TokenTimeoutInfo {
        private String tokenValue;
        private String loginId;
        private String deviceType;
        private long activeTimeout;      // 活跃超时剩余时间（秒）
        private long timeout;            // 固定超时剩余时间（秒）
        private String activeTimeoutDesc;
        private String timeoutDesc;
        private boolean isActive;
        private Date lastAccessTime;
        private UserOnlineDTO userOnlineInfo;
    }

    /**
     * 获取当前用户的Token超时信息
     */
    public TokenTimeoutInfo getCurrentUserTokenInfo() {
        return getTokenInfo(StpUtil.getTokenValue());
    }

    /**
     * 获取指定Token的超时信息
     */
    public TokenTimeoutInfo getTokenInfo(String tokenValue) {
        if (StrUtil.isBlank(tokenValue)) {
            return null;
        }

        try {
            TokenTimeoutInfo info = new TokenTimeoutInfo();
            info.setTokenValue(tokenValue);
            
            // 获取登录ID
            Object loginId = StpUtil.stpLogic.getLoginIdByToken(tokenValue);
            info.setLoginId(loginId != null ? loginId.toString() : null);
            
            // 获取设备类型
            info.setDeviceType(StpUtil.stpLogic.getLoginDeviceByToken(tokenValue));
            
            // 获取超时时间
            info.setActiveTimeout(StpUtil.stpLogic.getTokenActiveTimeoutByToken(tokenValue));
            info.setTimeout(StpUtil.stpLogic.getTokenTimeout(tokenValue));
            
            // 设置描述信息
            info.setActiveTimeoutDesc(formatTimeoutDesc(info.getActiveTimeout(), "活跃超时"));
            info.setTimeoutDesc(formatTimeoutDesc(info.getTimeout(), "固定超时"));
            
            // 检查是否活跃
            info.isActive = StpUtil.stpLogic.getTokenActiveTimeoutByToken(tokenValue) >= -1;
            
            // 获取在线用户信息
            UserOnlineDTO onlineInfo = RedisUtils.getCacheObject(CacheConstants.ONLINE_TOKEN_KEY + tokenValue);
            info.setUserOnlineInfo(onlineInfo);
            
            if (onlineInfo != null && onlineInfo.getLoginTime() != null) {
                info.setLastAccessTime(new Date(onlineInfo.getLoginTime()));
            }
            
            return info;
            
        } catch (Exception e) {
            log.warn("获取Token超时信息失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 获取所有在线用户的Token超时信息
     */
    public List<TokenTimeoutInfo> getAllOnlineTokenInfo() {
        try {
            // 获取所有在线token
            List<String> tokens = StpUtil.searchTokenValue("", 0, -1, false);
            
            if (CollUtil.isEmpty(tokens)) {
                return new ArrayList<>();
            }
            
            return tokens.stream()
                .map(this::getTokenInfo)
                .filter(Objects::nonNull)
                .filter(info -> info.isActive() && info.getActiveTimeout() > -2)
                .collect(Collectors.toList());
                
        } catch (Exception e) {
            log.error("获取所有在线Token信息失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取指定用户的Token超时信息
     */
    public List<TokenTimeoutInfo> getUserTokenInfo(String loginId) {
        try {
            // 获取指定用户的所有token
            List<String> tokens = StpUtil.getTokenValueListByLoginId(loginId);
            
            if (CollUtil.isEmpty(tokens)) {
                return new ArrayList<>();
            }
            
            return tokens.stream()
                .map(this::getTokenInfo)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
                
        } catch (Exception e) {
            log.error("获取用户Token信息失败: {}", loginId, e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取即将过期的Token列表
     */
    public List<TokenTimeoutInfo> getExpiringSoonTokens(int activeTimeoutSeconds, int timeoutSeconds) {
        List<TokenTimeoutInfo> allTokens = getAllOnlineTokenInfo();
        
        return allTokens.stream()
            .filter(info -> info.getActiveTimeout() > 0 && info.getActiveTimeout() <= activeTimeoutSeconds)
            .filter(info -> info.getTimeout() > 0 && info.getTimeout() <= timeoutSeconds)
            .collect(Collectors.toList());
    }

    /**
     * 获取即将因不活跃而过期的Token
     */
    public List<TokenTimeoutInfo> getExpiringByInactiveTokens(int seconds) {
        List<TokenTimeoutInfo> allTokens = getAllOnlineTokenInfo();
        
        return allTokens.stream()
            .filter(info -> info.getActiveTimeout() > 0 && info.getActiveTimeout() <= seconds)
            .collect(Collectors.toList());
    }

    /**
     * 获取即将达到绝对过期时间的Token
     */
    public List<TokenTimeoutInfo> getExpiringByAbsoluteTimeout(int seconds) {
        List<TokenTimeoutInfo> allTokens = getAllOnlineTokenInfo();
        
        return allTokens.stream()
            .filter(info -> info.getTimeout() > 0 && info.getTimeout() <= seconds)
            .collect(Collectors.toList());
    }

    /**
     * 格式化超时时间描述
     */
    private String formatTimeoutDesc(long timeout, String type) {
        if (timeout == -1) {
            return type + ": 永不过期";
        } else if (timeout == -2) {
            return type + ": 已过期";
        } else if (timeout <= 0) {
            return type + ": 即将过期";
        } else {
            String timeStr;
            if (timeout < 60) {
                timeStr = timeout + "秒";
            } else if (timeout < 3600) {
                timeStr = (timeout / 60) + "分钟" + (timeout % 60) + "秒";
            } else if (timeout < 86400) {
                timeStr = (timeout / 3600) + "小时" + ((timeout % 3600) / 60) + "分钟";
            } else {
                timeStr = (timeout / 86400) + "天" + ((timeout % 86400) / 3600) + "小时";
            }
            return type + ": " + timeStr;
        }
    }

    /**
     * 打印Token超时信息（用于调试）
     */
    public void printTokenInfo(String tokenValue) {
        TokenTimeoutInfo info = getTokenInfo(tokenValue);
        if (info != null) {
            System.out.println("=== Token超时信息 ===");
            System.out.println("Token值: " + info.getTokenValue());
            System.out.println("登录ID: " + info.getLoginId());
            System.out.println("设备类型: " + info.getDeviceType());
            System.out.println("活跃超时: " + info.getActiveTimeoutDesc());
            System.out.println("固定超时: " + info.getTimeoutDesc());
            System.out.println("是否活跃: " + (info.isActive() ? "是" : "否"));
            if (info.getUserOnlineInfo() != null) {
                System.out.println("用户名: " + info.getUserOnlineInfo().getUserName());
                System.out.println("IP地址: " + info.getUserOnlineInfo().getIpaddr());
                System.out.println("登录时间: " + new Date(info.getUserOnlineInfo().getLoginTime()));
            }
        } else {
            System.out.println("未找到Token信息或Token已过期");
        }
    }

    /**
     * 获取Token统计信息
     */
    public Map<String, Object> getTokenStatistics() {
        List<TokenTimeoutInfo> allTokens = getAllOnlineTokenInfo();
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalTokens", allTokens.size());
        
        // 按设备类型分组
        Map<String, Long> deviceStats = allTokens.stream()
            .collect(Collectors.groupingBy(
                info -> info.getDeviceType() != null ? info.getDeviceType() : "unknown",
                Collectors.counting()
            ));
        stats.put("deviceStats", deviceStats);
        
        // 即将过期的token
        long expiringByActive = allTokens.stream()
            .filter(info -> info.getActiveTimeout() > 0 && info.getActiveTimeout() <= 300)
            .count();
        long expiringByTimeout = allTokens.stream()
            .filter(info -> info.getTimeout() > 0 && info.getTimeout() <= 3600)
            .count();
            
        stats.put("expiringByActive", expiringByActive);
        stats.put("expiringByTimeout", expiringByTimeout);
        
        return stats;
    }
}