package org.heternal.chatserver;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class VideoProcessingService {

    @Value("${video.time:10000}")
    private long videoTimeInterval; // 视频分片时间间隔，默认10秒(10000毫秒)

    @Autowired
    private ImageToBase64Service imageToBase64Service;

    /**
     * 将视频按指定时间间隔分片，并将分片图像转换为Base64编码列表
     *
     * @param videoBytes 视频文件字节数组
     * @param videoFileName 视频文件名
     * @return Base64编码的图像字符串列表
     * @throws IOException 处理过程中可能发生的IO异常
     * @throws InterruptedException 执行外部命令时可能发生的中断异常
     */
    public List<String> processVideoToImages(byte[] videoBytes, String videoFileName) throws IOException, InterruptedException {
        System.out.println("VideoProcessingService: 开始处理视频: " + videoFileName);
        System.out.println("视频分片时间间隔: " + videoTimeInterval + " 毫秒");
        
        // 创建临时工作目录
        String workDir = "temp/" + UUID.randomUUID().toString();
        Path workPath = Paths.get(workDir);
        System.out.println("创建临时工作目录: " + workPath.toAbsolutePath());
        Files.createDirectories(workPath);

        try {
            // 保存上传的视频文件
            String videoExtension = getFileExtension(videoFileName);
            Path videoPath = workPath.resolve("input_video" + videoExtension);
            System.out.println("保存视频文件到: " + videoPath.toAbsolutePath());
            Files.write(videoPath, videoBytes);

            // 提取视频帧
            System.out.println("开始提取视频帧...");
            List<byte[]> images = extractFrames(videoPath.toString(), workPath.toString());
            System.out.println("成功提取 " + images.size() + " 帧图像");

            // 转换为Base64编码
            System.out.println("开始将图像转换为Base64编码...");
            List<String> base64Images = imageToBase64Service.convertImagesToBase64(images);
            System.out.println("Base64编码转换完成");
            
            return base64Images;
        } finally {
            // 清理临时文件
            System.out.println("清理临时工作目录: " + workPath.toAbsolutePath());
            deleteDirectory(workPath.toFile());
            System.out.println("临时工作目录清理完成");
        }
    }

    /**
     * 使用ffmpeg从视频中提取帧
     *
     * @param videoPath 视频文件路径
     * @param outputPath 输出目录路径
     * @return 图像字节数组列表
     * @throws IOException IO异常
     * @throws InterruptedException 中断异常
     */
    private List<byte[]> extractFrames(String videoPath, String outputPath) throws IOException, InterruptedException {
        List<byte[]> images = new ArrayList<>();
        System.out.println("extractFrames: 视频路径=" + videoPath + ", 输出路径=" + outputPath);

        // 构建ffmpeg命令: 每隔指定时间提取一帧
        String cmdFormat = "ffmpeg -i \"%s\" -vf fps=%f \"%s" + File.separator + "frame_%%04d.png\"";
        String cmd = String.format(
                cmdFormat,
                videoPath,
                1000.0 / videoTimeInterval, // fps = 1000ms / 时间间隔
                outputPath
        );
        
        System.out.println("执行FFmpeg命令: " + cmd);

        // 使用操作系统相关的命令执行方式
        Process process;
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            // Windows系统
            ProcessBuilder processBuilder = new ProcessBuilder();
            processBuilder.command("cmd.exe", "/c", cmd);
            processBuilder.redirectErrorStream(true);
            process = processBuilder.start();
        } else {
            // Linux/Unix/Mac系统
            process = Runtime.getRuntime().exec(new String[]{"/bin/sh", "-c", cmd});
        }

        // 读取输出流以便调试
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("FFmpeg输出: " + line);
        }
        
        int exitCode = process.waitFor();
        System.out.println("FFmpeg命令执行完成，退出码: " + exitCode);

        // 读取生成的图像文件
        File outputDir = new File(outputPath);
        File[] imageFiles = outputDir.listFiles((dir, name) -> name.startsWith("frame_") && name.endsWith(".png"));

        if (imageFiles != null) {
            System.out.println("找到 " + imageFiles.length + " 个图像文件");
            // 按文件名字典序排序确保帧顺序正确
            java.util.Arrays.sort(imageFiles, (f1, f2) -> f1.getName().compareTo(f2.getName()));

            for (File imageFile : imageFiles) {
                System.out.println("读取图像文件: " + imageFile.getName());
                byte[] imageBytes = Files.readAllBytes(imageFile.toPath());
                images.add(imageBytes);
            }
        } else {
            System.out.println("未找到任何图像文件");
        }

        return images;
    }

    /**
     * 从视频中提取音频并保存为m4a格式
     *
     * @param videoBytes 视频文件字节数组
     * @param videoFileName 视频文件名
     * @return 音频文件的字节数组
     * @throws IOException IO异常
     * @throws InterruptedException 中断异常
     */
    public byte[] extractAudioFromVideo(byte[] videoBytes, String videoFileName) throws IOException, InterruptedException {
        System.out.println("extractAudioFromVideo: 开始处理视频: " + videoFileName);
        
        // 创建临时工作目录
        String workDir = "temp/" + UUID.randomUUID().toString();
        Path workPath = Paths.get(workDir);
        System.out.println("创建临时工作目录: " + workPath.toAbsolutePath());
        Files.createDirectories(workPath);

        try {
            // 保存上传的视频文件
            String videoExtension = getFileExtension(videoFileName);
            Path videoPath = workPath.resolve("input_video" + videoExtension);
            System.out.println("保存视频文件到: " + videoPath.toAbsolutePath());
            Files.write(videoPath, videoBytes);

            // 提取音频
            System.out.println("开始提取音频...");
            byte[] audioBytes = extractAudio(videoPath.toString(), workPath.toString());
            System.out.println("音频提取完成");

            return audioBytes;
        } finally {
            // 清理临时文件
            System.out.println("清理临时工作目录: " + workPath.toAbsolutePath());
            deleteDirectory(workPath.toFile());
            System.out.println("临时工作目录清理完成");
        }
    }

    /**
     * 从视频中提取字幕文件
     *
     * @param videoBytes 视频文件字节数组
     * @param videoFileName 视频文件名
     * @return 字幕文件的字节数组
     * @throws IOException IO异常
     * @throws InterruptedException 中断异常
     */
    public byte[] extractSubtitleFromVideo(byte[] videoBytes, String videoFileName) throws IOException, InterruptedException {
        System.out.println("extractSubtitleFromVideo: 开始处理视频: " + videoFileName);
        
        // 创建临时工作目录
        String workDir = "temp/" + UUID.randomUUID().toString();
        Path workPath = Paths.get(workDir);
        System.out.println("创建临时工作目录: " + workPath.toAbsolutePath());
        Files.createDirectories(workPath);

        try {
            // 保存上传的视频文件
            String videoExtension = getFileExtension(videoFileName);
            Path videoPath = workPath.resolve("input_video" + videoExtension);
            System.out.println("保存视频文件到: " + videoPath.toAbsolutePath());
            Files.write(videoPath, videoBytes);

            // 提取字幕
            System.out.println("开始提取字幕...");
            byte[] subtitleBytes = extractSubtitle(videoPath.toString(), workPath.toString());
            System.out.println("字幕提取完成");

            return subtitleBytes;
        } finally {
            // 清理临时文件
            System.out.println("清理临时工作目录: " + workPath.toAbsolutePath());
            deleteDirectory(workPath.toFile());
            System.out.println("临时工作目录清理完成");
        }
    }

    /**
     * 从视频文件路径中提取音频
     *
     * @param videoPath 视频文件路径
     * @param outputPath 输出目录路径
     * @return 音频文件的字节数组
     * @throws IOException IO异常
     * @throws InterruptedException 中断异常
     */
    private byte[] extractAudio(String videoPath, String outputPath) throws IOException, InterruptedException {
        System.out.println("extractAudio: 视频路径=" + videoPath + ", 输出路径=" + outputPath);
        
        // 构建ffmpeg命令: 提取音频并保存为m4a格式
        String cmdFormat = "ffmpeg -i \"%s\" -vn -c:a copy \"%s" + File.separator + "audio.m4a\"";
        String cmd = String.format(cmdFormat, videoPath, outputPath);
        
        System.out.println("执行FFmpeg音频提取命令: " + cmd);

        // 使用操作系统相关的命令执行方式
        Process process;
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            // Windows系统
            ProcessBuilder processBuilder = new ProcessBuilder();
            processBuilder.command("cmd.exe", "/c", cmd);
            processBuilder.redirectErrorStream(true);
            process = processBuilder.start();
        } else {
            // Linux/Unix/Mac系统
            process = Runtime.getRuntime().exec(new String[]{"/bin/sh", "-c", cmd});
        }

        // 读取输出流以便调试
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("FFmpeg音频提取输出: " + line);
        }
        
        int exitCode = process.waitFor();
        System.out.println("FFmpeg音频提取命令执行完成，退出码: " + exitCode);

        // 读取生成的音频文件
        File audioFile = new File(outputPath + File.separator + "audio.m4a");
        if (audioFile.exists()) {
            System.out.println("成功读取音频文件: " + audioFile.getName());
            return Files.readAllBytes(audioFile.toPath());
        } else {
            System.out.println("音频文件提取失败，文件不存在");
            throw new IOException("音频文件提取失败");
        }
    }

    /**
     * 从视频文件路径中提取字幕文件
     *
     * @param videoPath 视频文件路径
     * @param outputPath 输出目录路径
     * @return 字幕文件的字节数组
     * @throws IOException IO异常
     * @throws InterruptedException 中断异常
     */
    private byte[] extractSubtitle(String videoPath, String outputPath) throws IOException, InterruptedException {
        System.out.println("extractSubtitle: 视频路径=" + videoPath + ", 输出路径=" + outputPath);
        
        // 构建ffmpeg命令: 提取第一个字幕流并保存为srt格式
        String cmdFormat = "ffmpeg -i \"%s\" -map 0:s:0 \"%s" + File.separator + "subtitle.srt\"";
        String cmd = String.format(cmdFormat, videoPath, outputPath);
        
        System.out.println("执行FFmpeg字幕提取命令: " + cmd);

        // 使用操作系统相关的命令执行方式
        Process process;
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            // Windows系统
            ProcessBuilder processBuilder = new ProcessBuilder();
            processBuilder.command("cmd.exe", "/c", cmd);
            processBuilder.redirectErrorStream(true);
            process = processBuilder.start();
        } else {
            // Linux/Unix/Mac系统
            process = Runtime.getRuntime().exec(new String[]{"/bin/sh", "-c", cmd});
        }

        // 读取输出流以便调试
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("FFmpeg字幕提取输出: " + line);
        }
        
        int exitCode = process.waitFor();
        System.out.println("FFmpeg字幕提取命令执行完成，退出码: " + exitCode);

        // 读取生成的字幕文件
        File subtitleFile = new File(outputPath + File.separator + "subtitle.srt");
        if (subtitleFile.exists()) {
            System.out.println("成功读取字幕文件: " + subtitleFile.getName());
            return Files.readAllBytes(subtitleFile.toPath());
        } else {
            System.out.println("字幕文件提取失败，文件不存在");
            throw new IOException("字幕文件提取失败");
        }
    }

    /**
     * 获取文件扩展名
     *
     * @param fileName 文件名
     * @return 文件扩展名
     */
    private String getFileExtension(String fileName) {
        if (fileName == null || fileName.lastIndexOf(".") == -1) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf("."));
    }

    /**
     * 递归删除目录及其内容
     *
     * @param directoryToBeDeleted 待删除的目录
     * @return 删除是否成功
     */
    private boolean deleteDirectory(File directoryToBeDeleted) {
        System.out.println("删除目录: " + directoryToBeDeleted.getAbsolutePath());
        File[] allContents = directoryToBeDeleted.listFiles();
        if (allContents != null) {
            for (File file : allContents) {
                deleteDirectory(file);
            }
        }
        return directoryToBeDeleted.delete();
    }
}
