package org.heternal.chatserver;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    @Value("${wechat.appid:your-appid}")
    private String appid;

    @Value("${wechat.secret:your-secret}")
    private String secret;

    @Autowired
    private SessionService sessionService;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 微信登录接口 - 根据前端的code获取用户信息和session_key
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> requestData) {
        String code = requestData.get("code");
        if (code == null || code.isEmpty()) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", "登录失败：缺少code参数");
            return ResponseEntity.badRequest().body(errorResponse);
        }

        // 向微信服务器发送请求获取session_key和openid
        String url = String.format(
                "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code",
                appid, secret, code
        );

        try {
            // 调用微信接口获取用户信息
            String response = restTemplate.getForObject(url, String.class);
            if (response != null) {
                // 手动解析JSON响应
                Map<String, Object> wxResponse = parseJsonResponse(response);

                if (wxResponse.containsKey("openid")) {
                    String openid = (String) wxResponse.get("openid");

                    // 检查是否有错误
                    if (wxResponse.containsKey("errcode")) {
                        Integer errcode = Integer.valueOf(wxResponse.get("errcode").toString());
                        if (errcode != 0) {
                            String errmsg = (String) wxResponse.getOrDefault("errmsg", "未知错误");
                            Map<String, Object> errorResponse = new HashMap<>();
                            errorResponse.put("success", false);
                            errorResponse.put("message", "微信登录失败：" + errmsg);
                            return ResponseEntity.badRequest().body(errorResponse);
                        }
                    }

                    // 生成自定义登录态（session_key）
                    String sessionKey = generateSessionKey();

                    // 保存到会话服务中
                    sessionService.saveSession(sessionKey, openid);

                    // 构造成功响应
                    Map<String, Object> successResponse = new HashMap<>();
                    successResponse.put("success", true);
                    successResponse.put("session_key", sessionKey);
                    successResponse.put("openid", openid);
                    successResponse.put("message", "登录成功");

                    return ResponseEntity.ok(successResponse);
                } else {
                    // 微信返回错误信息
                    Map<String, Object> errorResponse = new HashMap<>();
                    errorResponse.put("success", false);
                    errorResponse.put("message", "获取用户信息失败：" + response);
                    return ResponseEntity.badRequest().body(errorResponse);
                }
            } else {
                // 请求失败
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("success", false);
                errorResponse.put("message", "请求微信服务器失败");
                return ResponseEntity.badRequest().body(errorResponse);
            }
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", "登录过程中发生错误: " + e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 验证登录状态接口
     */
    @PostMapping("/check-session")
    public ResponseEntity<Map<String, Object>> checkSession(@RequestBody Map<String, String> requestData) {
        String sessionKey = requestData.get("session_key");
        Map<String, Object> response = new HashMap<>();

        if (sessionKey == null || sessionKey.isEmpty()) {
            response.put("valid", false);
            response.put("message", "缺少session_key参数");
            return ResponseEntity.ok(response);
        }

        boolean isValid = sessionService.validateSession(sessionKey);
        response.put("valid", isValid);
        response.put("message", isValid ? "会话有效" : "会话无效或已过期");

        return ResponseEntity.ok(response);
    }

    /**
     * 解析JSON响应
     */
    private Map<String, Object> parseJsonResponse(String response) {
        Map<String, Object> result = new HashMap<>();

        // 移除首尾的花括号
        String content = response.trim();
        if (content.startsWith("{") && content.endsWith("}")) {
            content = content.substring(1, content.length() - 1);
        }

        // 分割JSON对
        String[] pairs = content.split(",(?=\\s*\"\\w+\")");

        for (String pair : pairs) {
            // 分割键值对
            int colonIndex = pair.indexOf(':');
            if (colonIndex > 0) {
                String key = pair.substring(0, colonIndex).trim();
                String value = pair.substring(colonIndex + 1).trim();

                // 清理键的引号
                if (key.startsWith("\"") && key.endsWith("\"")) {
                    key = key.substring(1, key.length() - 1);
                }

                // 清理值的引号
                if (value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }

                result.put(key, value);
            }
        }

        return result;
    }

    /**
     * 生成会话密钥
     */
    private String generateSessionKey() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
