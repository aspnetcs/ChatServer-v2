package org.heternal.chatserver;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
public class VideoController {

    @Autowired
    private VideoProcessingService videoProcessingService;

    /**
     * 处理视频文件，将其按指定时间间隔分片，并将分片图像转换为Base64编码后以JSON格式返回
     *
     * @param file 上传的视频文件
     * @return 包含Base64编码图像字符串列表的ResponseEntity
     */
    @PostMapping("/video")
    public ResponseEntity<?> processVideo(@RequestParam("file") MultipartFile file) {
        try {
            System.out.println("开始处理视频文件: " + file.getOriginalFilename());
            System.out.println("文件大小: " + file.getSize() + " bytes");
            
            if (file.isEmpty()) {
                System.out.println("用户上传了空的视频文件");
                return ResponseEntity.badRequest().body("请选择一个视频文件");
            }

            // 处理视频并获取Base64编码的图像列表
            System.out.println("调用视频处理服务...");
            List<String> base64Images = videoProcessingService.processVideoToImages(
                    file.getBytes(),
                    file.getOriginalFilename()
            );
            System.out.println("视频处理完成，共生成 " + base64Images.size() + " 帧图像");

            // 返回JSON结果
            return ResponseEntity.ok(base64Images);
        } catch (Exception e) {
            System.out.println("处理视频时发生错误: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500).body("处理视频时发生错误: " + e.getMessage());
        }
    }
}
