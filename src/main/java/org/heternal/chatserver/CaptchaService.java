package org.heternal.chatserver;

import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

@Service
public class CaptchaService {

    private final ConcurrentHashMap<String, CaptchaEntry> captchaStore = new ConcurrentHashMap<>();
    private static final long EXPIRATION_TIME = 5 * 60 * 1000L; // 5分钟
    private ScheduledExecutorService scheduler;

    // 图像尺寸常量
    private static final int WIDTH = 310;
    private static final int HEIGHT = 155;
    private static final int PUZZLE_SIZE = 50;
    private static final int BUMP_SIZE = 10;        // 凸起尺寸
    private static final int Y_POSITION = 120;      // 拼图块固定Y坐标

    @PostConstruct
    public void init() {
        scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(this::cleanupExpiredEntries, 1, 1, TimeUnit.MINUTES);
    }

    @PreDestroy
    public void destroy() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    /**
     * 生成验证码
     */
    public Map<String, Object> generateCaptcha() {
        String captchaId = UUID.randomUUID().toString();
        int targetX = (int) (Math.random() * (WIDTH - PUZZLE_SIZE - 20)) + 10; // 随机目标位置

        BufferedImage background = createBackgroundImage(WIDTH, HEIGHT);
        BufferedImage puzzlePiece = createPuzzlePiece(background, targetX, Y_POSITION, PUZZLE_SIZE, PUZZLE_SIZE);
        BufferedImage backgroundWithHole = removePuzzlePiece(background, targetX, Y_POSITION, PUZZLE_SIZE, PUZZLE_SIZE);

        String imageBase64 = imageToBase64(backgroundWithHole);
        String puzzleBase64 = imageToBase64(puzzlePiece);

        captchaStore.put(captchaId, new CaptchaEntry(targetX, System.currentTimeMillis()));

        return Map.of(
                "captchaId", captchaId,
                "image", imageBase64,
                "puzzlePiece", puzzleBase64,
                "x", 0,
                "y", Y_POSITION,
                "width", PUZZLE_SIZE,
                "height", PUZZLE_SIZE
        );
    }

    /**
     * 验证拼图位置
     */
    public boolean verifyCaptcha(String captchaId, int position) {
        CaptchaEntry entry = captchaStore.get(captchaId);
        if (entry == null) return false;
        if (System.currentTimeMillis() - entry.createTime > EXPIRATION_TIME) {
            captchaStore.remove(captchaId);
            return false;
        }
        int diff = Math.abs(position - entry.targetX);
        boolean success = diff <= 5; // 容差5像素
        if (success) captchaStore.remove(captchaId);
        return success;
    }

    private void cleanupExpiredEntries() {
        long now = System.currentTimeMillis();
        captchaStore.entrySet().removeIf(entry -> now - entry.getValue().createTime > EXPIRATION_TIME);
    }

    // ==================== 图像处理部分 ====================

    /**
     * 创建风景背景：蓝天、白云、太阳、彩虹、高山、草地、鲜花
     */
    private BufferedImage createBackgroundImage(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. 天空渐变（顶部深蓝，底部浅蓝）
        Color skyTop = new Color(30, 144, 255);      // 天蓝
        Color skyBottom = new Color(135, 206, 235);  // 浅蓝
        GradientPaint skyGradient = new GradientPaint(0, 0, skyTop, 0, height, skyBottom);
        g2d.setPaint(skyGradient);
        g2d.fillRect(0, 0, width, height);

        // 2. 太阳（右上角）
        int sunX = width - 40;
        int sunY = 30;
        int sunRadius = 18;
        // 太阳光芒（半透明射线）
        g2d.setColor(new Color(255, 255, 0, 80));
        g2d.setStroke(new BasicStroke(1.5f));
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            int x1 = sunX + (int) (Math.cos(angle) * sunRadius * 1.5);
            int y1 = sunY + (int) (Math.sin(angle) * sunRadius * 1.5);
            int x2 = sunX + (int) (Math.cos(angle) * sunRadius * 2.5);
            int y2 = sunY + (int) (Math.sin(angle) * sunRadius * 2.5);
            g2d.drawLine(x1, y1, x2, y2);
        }
        // 太阳本体
        g2d.setColor(Color.YELLOW);
        g2d.fillOval(sunX - sunRadius / 2, sunY - sunRadius / 2, sunRadius, sunRadius);

        // 3. 白云（半透明白色椭圆）
        g2d.setColor(new Color(255, 255, 255, 200));
        // 第一朵云
        g2d.fillOval(50, 20, 40, 20);
        g2d.fillOval(70, 15, 40, 25);
        g2d.fillOval(30, 25, 35, 20);
        // 第二朵云
        g2d.fillOval(180, 35, 45, 22);
        g2d.fillOval(200, 30, 40, 25);
        g2d.fillOval(160, 40, 35, 20);

        // 4. 彩虹（七色半透明弧线）
        int rainbowX = 40;
        int rainbowY = 50;
        int rainbowRadius = 70;
        Color[] rainbowColors = {
            new Color(255, 0, 0, 70),     // 红
            new Color(255, 165, 0, 70),   // 橙
            new Color(255, 255, 0, 70),   // 黄
            new Color(0, 255, 0, 70),     // 绿
            new Color(0, 255, 255, 70),   // 青
            new Color(0, 0, 255, 70),     // 蓝
            new Color(128, 0, 128, 70)    // 紫
        };
        g2d.setStroke(new BasicStroke(3.0f));
        for (int i = 0; i < rainbowColors.length; i++) {
            g2d.setColor(rainbowColors[i]);
            int r = rainbowRadius - i * 4; // 每层递减
            g2d.drawArc(rainbowX, rainbowY, r * 2, r, 180, 180);
        }

        // 5. 高山（深绿色多边形）
        int[] mountain1X = {0, 50, 100, 150, 200, width, width, 0};
        int[] mountain1Y = {height, 90, 60, 80, 110, 140, height, height};
        g2d.setColor(new Color(34, 139, 34, 200)); // 森林绿
        g2d.fillPolygon(mountain1X, mountain1Y, mountain1X.length);

        // 第二座山（稍远，颜色更淡）
        int[] mountain2X = {0, 80, 130, 180, 230, width, width, 0};
        int[] mountain2Y = {height, 100, 70, 90, 120, 150, height, height};
        g2d.setColor(new Color(60, 179, 113, 160)); // 海洋绿
        g2d.fillPolygon(mountain2X, mountain2Y, mountain2X.length);

        // 6. 草地（底部绿色区域）
        g2d.setColor(new Color(124, 252, 0, 150)); // 草绿半透明
        g2d.fillRect(0, height - 30, width, 30);

        // 7. 小草（短线）
        g2d.setColor(new Color(34, 139, 34));
        g2d.setStroke(new BasicStroke(1));
        for (int i = 0; i < 20; i++) {
            int x = (int) (Math.random() * width);
            int y = height - 30 + (int) (Math.random() * 15);
            int bladeHeight = (int) (Math.random() * 10 + 5);
            g2d.drawLine(x, y, x + (int) (Math.random() * 3 - 1), y - bladeHeight);
        }

        // 8. 鲜花（彩色小圆点）
        for (int i = 0; i < 30; i++) {
            int x = (int) (Math.random() * width);
            int y = height - 30 + (int) (Math.random() * 20);
            Color flowerColor = new Color(
                (int) (Math.random() * 200 + 55),
                (int) (Math.random() * 200 + 55),
                (int) (Math.random() * 200 + 55),
                150
            );
            g2d.setColor(flowerColor);
            g2d.fillOval(x, y, 5, 5);
            // 花蕊
            g2d.setColor(Color.YELLOW);
            g2d.fillOval(x + 2, y + 2, 2, 2);
        }

        g2d.dispose();
        return image;
    }

    /**
     * 创建拼图形状：圆角矩形 + 圆形凸起（右侧中间）
     */
    private Area createPuzzleShape(int x, int y, int width, int height) {
        RoundRectangle2D rect = new RoundRectangle2D.Double(x, y, width, height, 20, 20);
        Area area = new Area(rect);

        double bumpCenterX = x + width - BUMP_SIZE / 2.0;
        double bumpCenterY = y + height / 2.0;
        Ellipse2D bump = new Ellipse2D.Double(bumpCenterX - BUMP_SIZE / 2.0, bumpCenterY - BUMP_SIZE / 2.0, BUMP_SIZE, BUMP_SIZE);
        area.add(new Area(bump));
        return area;
    }

    /**
     * 提取拼图块，并添加深色边框
     */
    private BufferedImage createPuzzlePiece(BufferedImage source, int x, int y, int width, int height) {
        BufferedImage piece = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = piece.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        Area shape = createPuzzleShape(0, 0, width, height);
        g2d.setClip(shape);
        g2d.drawImage(source, -x, -y, null);

        // 绘制深色边框
        g2d.setClip(null);
        g2d.setColor(new Color(0, 0, 0, 180));
        g2d.setStroke(new BasicStroke(2.0f));
        g2d.draw(shape);

        g2d.dispose();
        return piece;
    }

    /**
     * 从背景中移除拼图块区域，并在孔洞周围添加浅色阴影
     */
    private BufferedImage removePuzzlePiece(BufferedImage source, int x, int y, int width, int height) {
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.drawImage(source, 0, 0, null);

        // 创建孔洞
        g2d.setComposite(AlphaComposite.Clear);
        Area shape = createPuzzleShape(x, y, width, height);
        g2d.fill(shape);

        // 孔洞边缘添加浅色阴影
        g2d.setComposite(AlphaComposite.SrcOver);
        g2d.setColor(new Color(100, 100, 100, 50));
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.draw(shape);

        g2d.dispose();
        return result;
    }

    /**
     * 将 BufferedImage 转换为带 data URI 前缀的 Base64 字符串
     */
    private String imageToBase64(BufferedImage image) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", baos);
            byte[] bytes = baos.toByteArray();
            String base64 = Base64.getEncoder().encodeToString(bytes);
            return "data:image/png;base64," + base64;
        } catch (IOException e) {
            throw new RuntimeException("Failed to encode image to Base64", e);
        }
    }

    /**
     * 内部类：存储目标位置和创建时间
     */
    private static class CaptchaEntry {
        int targetX;
        long createTime;
        CaptchaEntry(int targetX, long createTime) {
            this.targetX = targetX;
            this.createTime = createTime;
        }
    }
}