package org.heternal.chatserver;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;
import java.nio.file.StandardCopyOption;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.ContentType;

@RestController
@RequestMapping("/api")
public class PdfToPngController {

    @Value("${pdf.cache.enabled:true}")
    private boolean pdfCacheEnabled;

    private static final String GOTENBERG_URL = "http://47.98.144.171:59178";

    private final PdfToPngService pdfToPngService;
    private final ImageToBase64Service imageToBase64Service;

    @Autowired
    public PdfToPngController(PdfToPngService pdfToPngService, ImageToBase64Service imageToBase64Service) {
        this.pdfToPngService = pdfToPngService;
        this.imageToBase64Service = imageToBase64Service;
    }

    @PostMapping("/document")
    public ResponseEntity<?> handleDocument(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body("请选择一个文件");
            }

            String originalFilename = file.getOriginalFilename();
            String fileExtension = getFileExtension(originalFilename).toLowerCase();

            switch (fileExtension) {
                case ".pdf":
                    return handlePdfDocument(file);
                case ".html":
                case ".htm":
                    return handleHtmlDocument(file);
                case ".md":
                    return handleMarkdownDocument(file);
                default:
                    return handleOtherDocument(file);
            }
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("处理文件时出错: " + e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("发生未知错误: " + e.getMessage());
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null || filename.lastIndexOf(".") == -1) {
            return "";
        }
        return filename.substring(filename.lastIndexOf("."));
    }

    private ResponseEntity<?> handlePdfDocument(MultipartFile file) throws IOException {
        // 缓存PDF文件
        Path cachedPdfPath = null;
        if (pdfCacheEnabled) {
            cachedPdfPath = cachePdfFile(file);
        }

        // 转换PDF为PNG并返回Base64
        List<byte[]> pngImages = pdfToPngService.convertPdfToPng(file.getBytes());
        List<String> base64Images = imageToBase64Service.convertImagesToBase64(pngImages);

        // 根据配置决定是否删除缓存
        if (!pdfCacheEnabled && cachedPdfPath != null && Files.exists(cachedPdfPath)) {
            Files.delete(cachedPdfPath);
        }

        return ResponseEntity.ok(base64Images);
    }

    private ResponseEntity<?> handleHtmlDocument(MultipartFile file) throws IOException {
        // 创建必要的目录
        Path htmlCacheDir = Paths.get("cache", "html", "html");
        Path htmlMainDir = Paths.get("cache", "html");
        Path pdfCacheDir = Paths.get("cache", "html", "pdf");
        
        Files.createDirectories(htmlCacheDir);
        Files.createDirectories(pdfCacheDir);

        // 保存原始HTML文件
        String originalFileName = file.getOriginalFilename();
        String uniqueFileName = UUID.randomUUID().toString() + getFileExtension(originalFileName);
        Path cachedHtmlPath = htmlCacheDir.resolve(uniqueFileName);
        Files.write(cachedHtmlPath, file.getBytes());

        // 复制为index.html
        Path indexPath = htmlMainDir.resolve("index.html");
        Files.copy(cachedHtmlPath, indexPath, StandardCopyOption.REPLACE_EXISTING);

        // 调用外部服务将HTML转换为PDF
        Path pdfPath = pdfCacheDir.resolve(UUID.randomUUID().toString() + ".pdf");
        convertHtmlToPdf(indexPath, pdfPath);

        // 读取转换后的PDF文件
        byte[] pdfBytes = Files.readAllBytes(pdfPath);

        // 转换PDF为PNG并返回Base64
        List<byte[]> pngImages = pdfToPngService.convertPdfToPng(pdfBytes);
        List<String> base64Images = imageToBase64Service.convertImagesToBase64(pngImages);

        // 根据配置决定是否删除缓存
        if (!pdfCacheEnabled) {
            Files.deleteIfExists(cachedHtmlPath);
            Files.deleteIfExists(indexPath);
            Files.deleteIfExists(pdfPath);
        }

        return ResponseEntity.ok(base64Images);
    }

    private ResponseEntity<?> handleMarkdownDocument(MultipartFile file) throws IOException {
        // 创建必要的目录
        Path mdCacheDir = Paths.get("cache", "Markdown", "md");
        Path mdMainDir = Paths.get("cache", "Markdown");
        Path pdfCacheDir = Paths.get("cache", "Markdown", "pdf");

        Files.createDirectories(mdCacheDir);
        Files.createDirectories(pdfCacheDir);

        // 保存原始MD文件
        String originalFileName = file.getOriginalFilename();
        String uniqueFileName = UUID.randomUUID().toString() + getFileExtension(originalFileName);
        Path cachedMdPath = mdCacheDir.resolve(uniqueFileName);
        Files.write(cachedMdPath, file.getBytes());

        // 复制为file.md
        Path fileMdPath = mdMainDir.resolve("file.md");
        Files.copy(cachedMdPath, fileMdPath, StandardCopyOption.REPLACE_EXISTING);

        // 获取index.html资源路径
        Path resourceIndexPath = Paths.get("src", "main", "resources", "index.html");

        // 调用外部服务将MD转换为PDF
        Path pdfPath = pdfCacheDir.resolve(UUID.randomUUID().toString() + ".pdf");
        convertMarkdownToPdf(resourceIndexPath, fileMdPath, pdfPath);

        // 读取转换后的PDF文件
        byte[] pdfBytes = Files.readAllBytes(pdfPath);

        // 转换PDF为PNG并返回Base64
        List<byte[]> pngImages = pdfToPngService.convertPdfToPng(pdfBytes);
        List<String> base64Images = imageToBase64Service.convertImagesToBase64(pngImages);

        // 根据配置决定是否删除缓存
        if (!pdfCacheEnabled) {
            Files.deleteIfExists(cachedMdPath);
            Files.deleteIfExists(fileMdPath);
            Files.deleteIfExists(pdfPath);
            // 注意：不要删除src/main/resources/index.html
        }

        return ResponseEntity.ok(base64Images);
    }

    private ResponseEntity<?> handleOtherDocument(MultipartFile file) throws IOException {
        // 创建必要的目录
        Path docCacheDir = Paths.get("cache", "Document");
        Path pdfCacheDir = Paths.get("cache", "Document", "pdf");

        Files.createDirectories(docCacheDir);
        Files.createDirectories(pdfCacheDir);

        // 保存原始文件
        String originalFileName = file.getOriginalFilename();
        String uniqueFileName = UUID.randomUUID().toString() + getFileExtension(originalFileName);
        Path cachedDocPath = docCacheDir.resolve(uniqueFileName);
        Files.write(cachedDocPath, file.getBytes());

        // 调用外部服务将文档转换为PDF
        Path pdfPath = pdfCacheDir.resolve(UUID.randomUUID().toString() + ".pdf");
        convertDocumentToPdf(cachedDocPath, pdfPath);

        // 读取转换后的PDF文件
        byte[] pdfBytes = Files.readAllBytes(pdfPath);

        // 转换PDF为PNG并返回Base64
        List<byte[]> pngImages = pdfToPngService.convertPdfToPng(pdfBytes);
        List<String> base64Images = imageToBase64Service.convertImagesToBase64(pngImages);

        // 根据配置决定是否删除缓存
        if (!pdfCacheEnabled) {
            Files.deleteIfExists(cachedDocPath);
            Files.deleteIfExists(pdfPath);
        }

        return ResponseEntity.ok(base64Images);
    }

    /**
     * 调用Gotenberg服务将HTML转换为PDF
     */
    private void convertHtmlToPdf(Path htmlPath, Path pdfOutputPath) throws IOException {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpPost post = new HttpPost(GOTENBERG_URL + "/forms/chromium/convert/html");
            
            HttpEntity entity = MultipartEntityBuilder.create()
                    .addBinaryBody("files", htmlPath.toFile(), ContentType.TEXT_HTML, "index.html")
                    .build();
                    
            post.setEntity(entity);
            
            try (CloseableHttpResponse response = httpClient.execute(post)) {
                HttpEntity responseEntity = response.getEntity();
                if (responseEntity != null) {
                    Files.write(pdfOutputPath, EntityUtils.toByteArray(responseEntity));
                    EntityUtils.consume(responseEntity);
                }
            }
        }
    }

    /**
     * 调用Gotenberg服务将Markdown转换为PDF
     */
    private void convertMarkdownToPdf(Path indexHtmlPath, Path markdownPath, Path pdfOutputPath) throws IOException {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpPost post = new HttpPost(GOTENBERG_URL + "/forms/chromium/convert/markdown");
            
            HttpEntity entity = MultipartEntityBuilder.create()
                    .addBinaryBody("files", indexHtmlPath.toFile(), ContentType.TEXT_HTML, "index.html")
                    .addBinaryBody("files", markdownPath.toFile(), ContentType.TEXT_PLAIN, "file.md")
                    .build();
                    
            post.setEntity(entity);
            
            try (CloseableHttpResponse response = httpClient.execute(post)) {
                HttpEntity responseEntity = response.getEntity();
                if (responseEntity != null) {
                    Files.write(pdfOutputPath, EntityUtils.toByteArray(responseEntity));
                    EntityUtils.consume(responseEntity);
                }
            }
        }
    }

    /**
     * 调用Gotenberg服务将其他文档转换为PDF
     */
    private void convertDocumentToPdf(Path documentPath, Path pdfOutputPath) throws IOException {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpPost post = new HttpPost(GOTENBERG_URL + "/forms/libreoffice/convert");
            
            HttpEntity entity = MultipartEntityBuilder.create()
                    .addBinaryBody("files", documentPath.toFile())
                    .build();
                    
            post.setEntity(entity);
            
            try (CloseableHttpResponse response = httpClient.execute(post)) {
                HttpEntity responseEntity = response.getEntity();
                if (responseEntity != null) {
                    Files.write(pdfOutputPath, EntityUtils.toByteArray(responseEntity));
                    EntityUtils.consume(responseEntity);
                }
            }
        }
    }

    /**
     * 将PDF文件缓存到服务器
     * @param file 上传的PDF文件
     * @throws IOException 当文件操作失败时抛出
     */
    private Path cachePdfFile(MultipartFile file) throws IOException {
        // 创建用于存储PDF文件的目录
        Path cacheDir = Paths.get("cache", "pdf");
        if (!Files.exists(cacheDir)) {
            Files.createDirectories(cacheDir);
        }

        // 生成唯一文件名
        String originalFilename = file.getOriginalFilename();
        String fileExtension = "";
        String fileNameWithoutExtension = originalFilename;

        if (originalFilename != null && originalFilename.contains(".")) {
            int lastDotIndex = originalFilename.lastIndexOf(".");
            fileExtension = originalFilename.substring(lastDotIndex);
            fileNameWithoutExtension = originalFilename.substring(0, lastDotIndex);
        }

        String timestamp = String.valueOf(System.currentTimeMillis());
        String cachedFileName = fileNameWithoutExtension + "_" + timestamp + fileExtension;

        // 保存文件到缓存目录
        Path cachedFilePath = cacheDir.resolve(cachedFileName);
        Files.write(cachedFilePath, file.getBytes());
        
        return cachedFilePath;
    }
    
    // 删除旧的PDF端点
    // @PostMapping("/pdftopng")
    // public ResponseEntity<?> convertPdfToPng(@RequestParam("file") MultipartFile file) { ... }
}
