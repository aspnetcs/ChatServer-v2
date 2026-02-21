package org.heternal.chatserver;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/captcha")
@CrossOrigin(origins = "*") // 允许跨域，便于前端调试
public class CaptchaController {

    @Autowired
    private CaptchaService captchaService;

    @GetMapping("/generate")
    public ResponseEntity<Map<String, Object>> generateCaptcha() {
        Map<String, Object> captchaData = captchaService.generateCaptcha();
        return ResponseEntity.ok(captchaData);
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verify(@RequestBody Map<String, Object> request) {
        Map<String, Object> response = new HashMap<>();

        Object captchaIdObj = request.get("captchaId");
        Object positionObj = request.get("position");

        if (captchaIdObj == null || positionObj == null) {
            response.put("success", false);
            response.put("message", "参数错误");
            return ResponseEntity.ok(response);
        }

        String captchaId = captchaIdObj.toString();
        int position;
        try {
            if (positionObj instanceof Number) {
                position = ((Number) positionObj).intValue();
            } else {
                position = Integer.parseInt(positionObj.toString());
            }
        } catch (NumberFormatException e) {
            response.put("success", false);
            response.put("message", "参数错误");
            return ResponseEntity.ok(response);
        }

        boolean success = captchaService.verifyCaptcha(captchaId, position);
        response.put("success", success);
        response.put("message", success ? "验证成功" : "验证失败");
        return ResponseEntity.ok(response);
    }
}