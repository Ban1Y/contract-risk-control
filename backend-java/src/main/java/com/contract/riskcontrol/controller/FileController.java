package com.contract.riskcontrol.controller;

import com.contract.riskcontrol.config.MinioConfig;
import com.contract.riskcontrol.dto.FileUploadResponse;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.FileStorageService;
import com.contract.riskcontrol.util.UploadValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "文件管理", description = "文件上传下载接口")
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService fileStorageService;
    private final MinioConfig minioConfig;

    public FileController(FileStorageService fileStorageService, MinioConfig minioConfig) {
        this.fileStorageService = fileStorageService;
        this.minioConfig = minioConfig;
    }

    @Operation(summary = "上传文件", description = "上传文件到MinIO对象存储")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FileUploadResponse> uploadFile(
            @Parameter(description = "上传的文件", schema = @Schema(type = "string", format = "binary"))
            @RequestPart("file") MultipartFile file) {
        
        UploadValidator.validateGeneric(file);

        String objectName = fileStorageService.uploadFile(file);
        String fileUrl = fileStorageService.getFileUrl(minioConfig.getBucketName(), objectName);
        String md5 = fileStorageService.calculateMd5(file);

        FileUploadResponse response = new FileUploadResponse(
                objectName,
                fileUrl,
                md5,
                file.getSize(),
                file.getContentType()
        );

        return Result.success(response);
    }

    @Operation(summary = "上传合同文件", description = "上传PDF合同文件到contracts存储桶")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE', 'LEGAL')")
    @PostMapping(value = "/upload/contract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FileUploadResponse> uploadContract(
            @Parameter(description = "合同PDF文件", schema = @Schema(type = "string", format = "binary"))
            @RequestPart("file") MultipartFile file) {
        
        UploadValidator.validateContract(file);

        String objectName = fileStorageService.uploadFile(file, "contracts");
        String fileUrl = fileStorageService.getFileUrl("contracts", objectName);
        String md5 = fileStorageService.calculateMd5(file);

        FileUploadResponse response = new FileUploadResponse(
                objectName,
                fileUrl,
                md5,
                file.getSize(),
                file.getContentType()
        );

        return Result.success(response);
    }

    @Operation(summary = "下载文件", description = "从MinIO下载文件")
    @GetMapping("/download")
    public ResponseEntity<byte[]> downloadFile(
            @Parameter(description = "存储桶名称") @RequestParam String bucketName,
            @Parameter(description = "文件名") @RequestParam String objectName) {
        
        validateAccess(bucketName, objectName);
        byte[] content = fileStorageService.downloadFile(bucketName, objectName);

        String safeName = objectName.replace("\"", "").replace("\r", "").replace("\n", "");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(content);
    }

    @Operation(summary = "删除文件", description = "从MinIO删除文件")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @DeleteMapping
    public Result<Void> deleteFile(
            @Parameter(description = "存储桶名称") @RequestParam String bucketName,
            @Parameter(description = "文件名") @RequestParam String objectName) {
        
        validateAccess(bucketName, objectName);
        fileStorageService.deleteFile(bucketName, objectName);
        return Result.success();
    }

    /**
     * 只允许访问系统自身的存储桶与合法对象名，避免跨桶读取与路径穿越。
     */
    private void validateAccess(String bucketName, String objectName) {
        boolean allowedBucket = "contracts".equals(bucketName)
                || minioConfig.getBucketName().equals(bucketName);
        if (!allowedBucket) {
            throw new BusinessException(403, "不允许访问该存储桶");
        }
        if (objectName == null || objectName.isBlank() || objectName.length() > 200
                || objectName.contains("..") || objectName.contains("\\")
                || objectName.startsWith("/")) {
            throw new BusinessException(400, "非法的文件名");
        }
    }
}
