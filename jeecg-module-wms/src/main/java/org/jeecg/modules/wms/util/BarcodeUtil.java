package org.jeecg.modules.wms.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.oConvertUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;

/**
 * 条码生成公共工具类
 * 职责：提供基于 ZXing 的 Code 128B 一维条码生成能力，输出 PNG 字节数组或 Data URI 格式 Base64 字符串，
 * 供储位条码打印、商品条码打印等业务模块复用。
 *
 * @Author: zrl
 * @Date: 2026-12-13
 * @Version: 2.0
 */
public final class BarcodeUtil {

    /** 默认条码图片宽度（像素） */
    public static final int DEFAULT_WIDTH = 300;

    /** 默认条码图片高度（像素） */
    public static final int DEFAULT_HEIGHT = 80;

    /** 默认条码左右留白（像素） */
    private static final int DEFAULT_MARGIN = 10;

    /** 黑色像素（条码条） */
    private static final int BLACK = 0xFF000000;

    /** 白色像素（条码背景） */
    private static final int WHITE = 0xFFFFFFFF;

    /** PNG Base64 Data URI 前缀 */
    private static final String PNG_BASE64_PREFIX = "data:image/png;base64,";

    private BarcodeUtil() {
    }

    /**
     * 使用默认尺寸生成 Code 128B 条码的 Base64 Data URI 字符串
     * 实现步骤：委托重载方法，采用默认宽高（300x80）生成 PNG 条码并编码为 Data URI。
     *
     * @param content 条码内容（仅支持可见 ASCII 字符，如储位编码 Z1A1-03-07）
     * @return {@code data:image/png;base64,...} 格式字符串
     */
    public static String generateCode128BBase64(String content) {
        return generateCode128BBase64(content, DEFAULT_WIDTH, DEFAULT_HEIGHT);
    }

    /**
     * 生成指定尺寸的 Code 128B 条码 Base64 Data URI 字符串
     * 实现步骤：生成 PNG 字节数组 -> Base64 编码并拼接 PNG Data URI 前缀。
     *
     * @param content 条码内容
     * @param width   条码宽度（像素，必须大于 0）
     * @param height  条码高度（像素，必须大于 0）
     * @return {@code data:image/png;base64,...} 格式字符串
     */
    public static String generateCode128BBase64(String content, int width, int height) {
        byte[] pngBytes = generateCode128BPngBytes(content, width, height);
        return PNG_BASE64_PREFIX + Base64.getEncoder().encodeToString(pngBytes);
    }

    /**
     * 生成指定尺寸的 Code 128B 条码 PNG 图片字节数组
     * 实现步骤：校验内容与尺寸合法性 -> 强制使用 Code 128B 字符集编码为 BitMatrix -> 渲染为 BufferedImage 并写出 PNG 字节流。
     *
     * @param content 条码内容
     * @param width   条码宽度（像素，必须大于 0）
     * @param height  条码高度（像素，必须大于 0）
     * @return PNG 图片字节数组
     */
    public static byte[] generateCode128BPngBytes(String content, int width, int height) {
        String trimmedContent = validateCode128BContent(content);
        validateDimensions(width, height);

        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, DEFAULT_MARGIN);
        // 显式强制采用 Code 128B 编码，符合储位/商品条码规范
        hints.put(EncodeHintType.FORCE_CODE_SET, "B");

        BitMatrix bitMatrix;
        try {
            bitMatrix = new Code128Writer().encode(trimmedContent, BarcodeFormat.CODE_128, width, height, hints);
        } catch (IllegalArgumentException e) {
            throw new JeecgBootException("条码内容不符合 Code 128B 编码规范：" + trimmedContent, e);
        }

        return toPngBytes(bitMatrix);
    }

    /**
     * 校验 Code 128B 条码内容非空且全部为可见 ASCII 字符（32~126）
     *
     * @param content 原始条码内容
     * @return 去除首尾空白后的条码内容
     */
    private static String validateCode128BContent(String content) {
        if (oConvertUtils.isEmpty(content) || content.trim().isEmpty()) {
            throw new JeecgBootException("条码内容不能为空");
        }
        String trimmed = content.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch < 32 || ch > 126) {
                throw new JeecgBootException("条码内容包含 Code 128B 不支持的字符：" + trimmed);
            }
        }
        return trimmed;
    }

    /**
     * 校验条码生成尺寸必须为正整数
     *
     * @param width  宽度（像素）
     * @param height 高度（像素）
     */
    private static void validateDimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new JeecgBootException("条码宽度和高度必须大于 0");
        }
    }

    /**
     * 将 ZXing BitMatrix 渲染为黑白 PNG 图片字节数组
     *
     * @param bitMatrix 条码位矩阵
     * @return PNG 字节数组
     */
    private static byte[] toPngBytes(BitMatrix bitMatrix) {
        int matrixWidth = bitMatrix.getWidth();
        int matrixHeight = bitMatrix.getHeight();
        BufferedImage image = new BufferedImage(matrixWidth, matrixHeight, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matrixWidth; x++) {
            for (int y = 0; y < matrixHeight; y++) {
                image.setRGB(x, y, bitMatrix.get(x, y) ? BLACK : WHITE);
            }
        }
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            ImageIO.write(image, "PNG", outputStream);
            return outputStream.toByteArray();
        } catch (IOException e) {
            throw new JeecgBootException("生成条码图片失败", e);
        }
    }
}
