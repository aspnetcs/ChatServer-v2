package org.heternal.chatserver;

import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.List;
import java.util.ArrayList;

@Service
public class ImageToBase64Service {

    /**
     * 将图片字节数组转换为Base64字符串
     * @param imageBytes 图片字节数组
     * @return Base64编码的字符串
     */
    public String convertImageToBase64(byte[] imageBytes) {
        return Base64.getEncoder().encodeToString(imageBytes);
    }

    /**
     * 将图片字节数组列表转换为Base64字符串列表
     * @param imageBytesList 图片字节数组列表
     * @return Base64编码的字符串列表
     */
    public List<String> convertImagesToBase64(List<byte[]> imageBytesList) {
        List<String> base64Images = new ArrayList<>();
        for (byte[] imageBytes : imageBytesList) {
            base64Images.add(convertImageToBase64(imageBytes));
        }
        return base64Images;
    }
}
