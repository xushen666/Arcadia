package com.arcadia.infrastructure.storage;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

// AI 辅助生成（S4.1）：严格执行 S1.3 §10 图片真实字节魔数校验、尺寸预检与完整解码校验。
@Component
public class ImageValidator {
    public static final long AVATAR_MAX_BYTES = 2L * 1024 * 1024;
    public static final int AVATAR_MAX_SIDE = 2048;
    public static final long GAME_MEDIA_MAX_BYTES = 10L * 1024 * 1024;
    public static final int GAME_MEDIA_MAX_SIDE = 8192;
    public static final long MAX_TOTAL_PIXELS = 32_000_000L;

    public record ValidatedImage(byte[] bytes, String contentType, String extension, int width, int height) {}

    public ValidatedImage validateAvatar(MultipartFile file) {
        return validate(file, AVATAR_MAX_BYTES, AVATAR_MAX_SIDE, (long) AVATAR_MAX_SIDE * AVATAR_MAX_SIDE);
    }

    public ValidatedImage validateGameMedia(MultipartFile file) {
        return validate(file, GAME_MEDIA_MAX_BYTES, GAME_MEDIA_MAX_SIDE, MAX_TOTAL_PIXELS);
    }

    private ValidatedImage validate(MultipartFile file, long maxBytes, int maxSide, long maxTotalPixels) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER);
        }
        if (file.getSize() > maxBytes) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE);
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
        if (bytes.length == 0) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER);
        }
        if (bytes.length > maxBytes) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE);
        }

        DetectedFormat format = detectMagicFormat(bytes);
        if (format == null) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE_TYPE);
        }

        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                    || width > maxSide || height > maxSide
                    || (long) width * (long) height > maxTotalPixels) {
                    throw new BusinessException(ErrorCode.INVALID_IMAGE);
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null || decoded.getWidth() != width || decoded.getHeight() != height) {
                    throw new BusinessException(ErrorCode.INVALID_IMAGE);
                }
                return new ValidatedImage(bytes, format.contentType(), format.extension(), width, height);
            } finally {
                reader.dispose();
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
    }

    private DetectedFormat detectMagicFormat(byte[] bytes) {
        if (bytes.length >= 3
            && (bytes[0] & 0xFF) == 0xFF
            && (bytes[1] & 0xFF) == 0xD8
            && (bytes[2] & 0xFF) == 0xFF) {
            return new DetectedFormat("image/jpeg", "jpg");
        }
        if (bytes.length >= 8
            && (bytes[0] & 0xFF) == 0x89
            && bytes[1] == 0x50
            && bytes[2] == 0x4E
            && bytes[3] == 0x47
            && bytes[4] == 0x0D
            && bytes[5] == 0x0A
            && bytes[6] == 0x1A
            && bytes[7] == 0x0A) {
            return new DetectedFormat("image/png", "png");
        }
        if (bytes.length >= 12
            && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
            && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new DetectedFormat("image/webp", "webp");
        }
        return null;
    }

    private record DetectedFormat(String contentType, String extension) {}
}
