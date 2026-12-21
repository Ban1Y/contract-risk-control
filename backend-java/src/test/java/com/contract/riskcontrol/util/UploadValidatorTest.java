package com.contract.riskcontrol.util;

import com.contract.riskcontrol.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("上传文件安全校验")
class UploadValidatorTest {

    private static final byte[] PDF_CONTENT =
            "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes(StandardCharsets.UTF_8);

    @Test
    @DisplayName("合法 PDF 通过校验")
    void validPdfPasses() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.pdf", "application/pdf", PDF_CONTENT);
        assertDoesNotThrow(() -> UploadValidator.validateContract(file));
    }

    @Test
    @DisplayName("伪造 PDF（文件头不匹配）被拒绝")
    void fakePdfRejected() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.pdf", "application/pdf",
                "just plain text".getBytes(StandardCharsets.UTF_8));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> UploadValidator.validateContract(file));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("非 PDF 扩展名被拒绝")
    void wrongExtensionRejected() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.docx", "application/pdf", PDF_CONTENT);
        assertThrows(BusinessException.class, () -> UploadValidator.validateContract(file));
    }

    @Test
    @DisplayName("超过 50MB 的合同文件被拒绝")
    void oversizedContractRejected() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(51L * 1024 * 1024);
        when(file.getOriginalFilename()).thenReturn("big.pdf");
        when(file.getContentType()).thenReturn("application/pdf");

        assertThrows(BusinessException.class, () -> UploadValidator.validateContract(file));
    }

    @Test
    @DisplayName("通用上传拒绝可执行文件类型")
    void genericUploadRejectsExecutable() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "virus.exe", "application/x-msdownload",
                "MZ".getBytes(StandardCharsets.UTF_8));
        assertThrows(BusinessException.class, () -> UploadValidator.validateGeneric(file));
    }
}
