package org.heternal.chatserver;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
public class SessionService {

    // 存储会话信息，key为session_key，value为openid和创建时间
    private final Map<String, SessionInfo> sessionMap = new ConcurrentHashMap<>();

    // 会话有效期（小时）
    private static final int SESSION_EXPIRE_HOURS = 24;

    /**
     * 保存会话信息
     */
    public void saveSession(String sessionKey, String openid) {
        SessionInfo sessionInfo = new SessionInfo(openid, LocalDateTime.now());
        sessionMap.put(sessionKey, sessionInfo);
    }

    /**
     * 获取会话中的openid
     */
    public String getOpenidBySessionKey(String sessionKey) {
        SessionInfo sessionInfo = sessionMap.get(sessionKey);
        if (sessionInfo != null) {
            // 检查会话是否过期
            if (sessionInfo.isExpired()) {
                // 如果过期则删除该会话
                sessionMap.remove(sessionKey);
                return null;
            }
            return sessionInfo.getOpenid();
        }
        return null;
    }

    /**
     * 验证会话是否有效
     */
    public boolean validateSession(String sessionKey) {
        return getOpenidBySessionKey(sessionKey) != null;
    }

    /**
     * 移除会话
     */
    public void removeSession(String sessionKey) {
        sessionMap.remove(sessionKey);
    }

    /**
     * 清理过期会话
     */
    public void cleanupExpiredSessions() {
        sessionMap.entrySet().removeIf(entry -> entry.getValue().isExpired());
    }

    /**
     * 会话信息内部类
     */
    private static class SessionInfo {
        private final String openid;
        private final LocalDateTime createTime;

        public SessionInfo(String openid, LocalDateTime createTime) {
            this.openid = openid;
            this.createTime = createTime;
        }

        public String getOpenid() {
            return openid;
        }

        public boolean isExpired() {
            return createTime.until(LocalDateTime.now(), ChronoUnit.HOURS) >= SESSION_EXPIRE_HOURS;
        }
    }
}
