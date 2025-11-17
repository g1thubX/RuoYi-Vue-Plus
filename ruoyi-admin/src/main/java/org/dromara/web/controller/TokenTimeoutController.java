package org.dromara.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.R;
import org.dromara.common.web.core.BaseController;
import org.dromara.web.utils.TokenTimeoutUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Token超时信息控制器
 * 提供查看和管理用户session超时信息的接口
 *
 * @author Lion Li
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/token-timeout")
public class TokenTimeoutController extends BaseController {

    private final TokenTimeoutUtils tokenTimeoutUtils;

    /**
     * 获取当前用户的Token超时信息
     */
    @GetMapping("/current")
    public R<TokenTimeoutUtils.TokenTimeoutInfo> getCurrentTokenInfo() {
        TokenTimeoutUtils.TokenTimeoutInfo info = tokenTimeoutUtils.getCurrentUserTokenInfo();
        return R.ok(info);
    }

    /**
     * 获取指定Token的超时信息
     */
    @GetMapping("/token/{token}")
    @SaCheckPermission("monitor:online:list")
    public R<TokenTimeoutUtils.TokenTimeoutInfo> getTokenInfo(@PathVariable String token) {
        TokenTimeoutUtils.TokenTimeoutInfo info = tokenTimeoutUtils.getTokenInfo(token);
        return R.ok(info);
    }

    /**
     * 获取指定用户的所有Token信息
     */
    @GetMapping("/user/{loginId}")
    @SaCheckPermission("monitor:online:list")
    public R<List<TokenTimeoutUtils.TokenTimeoutInfo>> getUserTokenInfo(@PathVariable String loginId) {
        List<TokenTimeoutUtils.TokenTimeoutInfo> tokens = tokenTimeoutUtils.getUserTokenInfo(loginId);
        return R.ok(tokens);
    }

    /**
     * 获取所有在线用户的Token信息
     */
    @GetMapping("/all")
    @SaCheckPermission("monitor:online:list")
    public R<List<TokenTimeoutUtils.TokenTimeoutInfo>> getAllOnlineTokenInfo() {
        List<TokenTimeoutUtils.TokenTimeoutInfo> tokens = tokenTimeoutUtils.getAllOnlineTokenInfo();
        return R.ok(tokens);
    }

    /**
     * 获取即将过期的Token列表
     */
    @GetMapping("/expiring")
    @SaCheckPermission("monitor:online:list")
    public R<List<TokenTimeoutUtils.TokenTimeoutInfo>> getExpiringSoonTokens(
            @RequestParam(defaultValue = "300") int activeTimeoutSeconds,
            @RequestParam(defaultValue = "3600") int timeoutSeconds) {
        
        List<TokenTimeoutUtils.TokenTimeoutInfo> tokens = 
            tokenTimeoutUtils.getExpiringSoonTokens(activeTimeoutSeconds, timeoutSeconds);
        return R.ok(tokens);
    }

    /**
     * 获取即将因不活跃而过期的Token
     */
    @GetMapping("/expiring/inactive")
    @SaCheckPermission("monitor:online:list")
    public R<List<TokenTimeoutUtils.TokenTimeoutInfo>> getExpiringByInactiveTokens(
            @RequestParam(defaultValue = "300") int seconds) {
        
        List<TokenTimeoutUtils.TokenTimeoutInfo> tokens = 
            tokenTimeoutUtils.getExpiringByInactiveTokens(seconds);
        return R.ok(tokens);
    }

    /**
     * 获取即将达到绝对过期时间的Token
     */
    @GetMapping("/expiring/absolute")
    @SaCheckPermission("monitor:online:list")
    public R<List<TokenTimeoutUtils.TokenTimeoutInfo>> getExpiringByAbsoluteTimeout(
            @RequestParam(defaultValue = "3600") int seconds) {
        
        List<TokenTimeoutUtils.TokenTimeoutInfo> tokens = 
            tokenTimeoutUtils.getExpiringByAbsoluteTimeout(seconds);
        return R.ok(tokens);
    }

    /**
     * 获取Token统计信息
     */
    @GetMapping("/statistics")
    @SaCheckPermission("monitor:online:list")
    public R<Map<String, Object>> getTokenStatistics() {
        Map<String, Object> stats = tokenTimeoutUtils.getTokenStatistics();
        return R.ok(stats);
    }

    /**
     * 调试接口：打印Token信息
     */
    @GetMapping("/debug/{token}")
    @SaCheckPermission("monitor:online:list")
    public R<String> debugToken(@PathVariable String token) {
        try {
            tokenTimeoutUtils.printTokenInfo(token);
            return R.ok("Token信息已打印到控制台");
        } catch (Exception e) {
            log.error("调试Token信息失败", e);
            return R.fail("调试失败: " + e.getMessage());
        }
    }

    /**
     * 检查当前用户会话状态
     */
    @GetMapping("/session-status")
    public R<Map<String, Object>> getSessionStatus() {
        try {
            TokenTimeoutUtils.TokenTimeoutInfo info = tokenTimeoutUtils.getCurrentUserTokenInfo();
            
            Map<String, Object> status = new java.util.HashMap<>();
            status.put("isValid", info != null && info.isActive());
            status.put("activeTimeout", info != null ? info.getActiveTimeout() : -2);
            status.put("timeout", info != null ? info.getTimeout() : -2);
            status.put("activeTimeoutDesc", info != null ? info.getActiveTimeoutDesc() : "未知");
            status.put("timeoutDesc", info != null ? info.getTimeoutDesc() : "未知");
            
            // 警告状态
            boolean needWarning = false;
            String warningMessage = "";
            
            if (info != null) {
                if (info.getActiveTimeout() > 0 && info.getActiveTimeout() <= 300) {
                    needWarning = true;
                    warningMessage = "活跃会话即将过期，请尽快操作";
                } else if (info.getTimeout() > 0 && info.getTimeout() <= 600) {
                    needWarning = true;
                    warningMessage = "登录即将过期，请重新登录";
                }
            }
            
            status.put("needWarning", needWarning);
            status.put("warningMessage", warningMessage);
            
            return R.ok(status);
            
        } catch (Exception e) {
            log.error("获取会话状态失败", e);
            return R.fail("获取会话状态失败: " + e.getMessage());
        }
    }

    /**
     * 前端轮询接口：获取会话倒计时
     */
    @GetMapping("/countdown")
    public R<Map<String, Object>> getSessionCountdown() {
        try {
            TokenTimeoutUtils.TokenTimeoutInfo info = tokenTimeoutUtils.getCurrentUserTokenInfo();
            
            Map<String, Object> countdown = new java.util.HashMap<>();
            
            if (info != null && info.isActive()) {
                countdown.put("activeTimeoutSeconds", Math.max(0, info.getActiveTimeout()));
                countdown.put("timeoutSeconds", Math.max(0, info.getTimeout()));
                countdown.put("isActive", true);
                
                // 计算剩余时间格式化
                countdown.put("activeTimeoutFormatted", formatSeconds(info.getActiveTimeout()));
                countdown.put("timeoutFormatted", formatSeconds(info.getTimeout()));
                
            } else {
                countdown.put("activeTimeoutSeconds", 0);
                countdown.put("timeoutSeconds", 0);
                countdown.put("isActive", false);
                countdown.put("activeTimeoutFormatted", "已过期");
                countdown.put("timeoutFormatted", "已过期");
            }
            
            return R.ok(countdown);
            
        } catch (Exception e) {
            log.error("获取会话倒计时失败", e);
            return R.fail("获取会话倒计时失败: " + e.getMessage());
        }
    }

    /**
     * 格式化秒数为可读格式
     */
    private String formatSeconds(long seconds) {
        if (seconds <= 0) {
            return "已过期";
        }
        
        if (seconds < 60) {
            return seconds + "秒";
        } else if (seconds < 3600) {
            return (seconds / 60) + "分钟" + (seconds % 60) + "秒";
        } else if (seconds < 86400) {
            return (seconds / 3600) + "小时" + ((seconds % 3600) / 60) + "分钟";
        } else {
            return (seconds / 86400) + "天" + ((seconds % 86400) / 3600) + "小时";
        }
    }
}