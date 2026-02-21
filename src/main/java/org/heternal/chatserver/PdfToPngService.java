package org.heternal.chatserver;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfToPngService {

    /**
     * 将PDF转换为PNG图片列表
     * @param pdfBytes PDF文件字节数组
     * @param dpi 渲染分辨率
     * @return PNG图片字节数组列表
     * @throws IOException 处理PDF或图片时出错
     */
    public List<byte[]> convertPdfToPng(byte[] pdfBytes, int dpi) throws IOException {
        List<byte[]> pngImages = new ArrayList<>();

        try (ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(pdfBytes);
             RandomAccessReadBuffer randomAccessReadBuffer = new RandomAccessReadBuffer(byteArrayInputStream);
             PDDocument document = Loader.loadPDF(randomAccessReadBuffer)) {

            PDFRenderer pdfRenderer = new PDFRenderer(document);

            for (int i = 0; i < document.getNumberOfPages(); i++) {
                BufferedImage image = pdfRenderer.renderImageWithDPI(i, dpi);

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, "PNG", baos);
                pngImages.add(baos.toByteArray());
            }
        }

        return pngImages;
    }

    /**
     * 将PDF转换为PNG图片列表，默认DPI为300
     * @param pdfBytes PDF文件字节数组
     * @return PNG图片字节数组列表
     * @throws IOException 处理PDF或图片时出错
     */
    public List<byte[]> convertPdfToPng(byte[] pdfBytes) throws IOException {
        return convertPdfToPng(pdfBytes, 300);
    }
}
