package com.contract.riskcontrol.util;

import com.contract.riskcontrol.exception.BusinessException;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.Locale;
import java.util.Set;

/**
 * 上传文件安全校验：类型白名单、大小上限、PDF 文件头（魔数）校验。
 * 仅在控制器这一系统边界调用，服务内部上传不再重复校验。
 */
public final class UploadValidator {

    /** 通用附件大小上限：20MB */
    private static final long MAX_GENERIC_SIZE = 20L * 1024 * 1024;
    /** 合同 PDF 大小上限：50MB */
    private static final long MAX_CONTRACT_SIZE = 50L * 1024 * 1024;

    private static final Set<String> GENERIC_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );

    private static final byte[] PDF_MAGIC = new byte[]{'%', 'P', 'D', 'F', '-'};

    private UploadValidator() {
    }

    /**
     * 校验通用附件：只允许 PDF / JPG / PNG，且不超过 20MB。
     */
    public static void validateGeneric(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_GENERIC_SIZE) {
            throw new BusinessException(400, "文件大小超过 20MB 限制，请压缩后重试");
        }
        String contentType = normalize(file.getContentType());
        if (!GENERIC_CONTENT_TYPES.contains(contentType)) {
            throw new BusinessException(400, "仅支持 PDF、JPG、PNG 格式的文件");
        }
        if ("application/pdf".equals(contentType)) {
            assertPdfMagic(file);
        }
    }

    /**
     * 校验合同文件：必须是真实 PDF（扩展名、MIME、文件头三重校验），且不超过 50MB。
     */
    public static void validateContract(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择要上传的合同文件");
        }
        if (file.getSize() > MAX_CONTRACT_SIZE) {
            throw new BusinessException(400, "合同文件大小超过 50MB 限制，请压缩后重试");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new BusinessException(400, "合同文件必须是 PDF 格式");
        }
        if (!"application/pdf".equals(normalize(file.getContentType()))) {
            throw new BusinessException(400, "合同文件 MIME 类型必须为 application/pdf");
        }
        assertPdfMagic(file);
    }

    private static void assertPdfMagic(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(PDF_MAGIC.length);
            if (header.length < PDF_MAGIC.length) {
                throw new BusinessException(400, "文件内容不是有效的 PDF");
            }
            for (int i = 0; i < PDF_MAGIC.length; i++) {
                if (header[i] != PDF_MAGIC[i]) {
                    throw new BusinessException(400, "文件内容不是有效的 PDF（文件头校验失败）");
                }
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(400, "读取上传文件失败，请重试");
        }
    }

    private static String normalize(String contentType) {
        return contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
    }
}
