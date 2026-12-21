package com.contract.riskcontrol.service.impl;

import com.contract.riskcontrol.config.MinioConfig;
import com.contract.riskcontrol.service.FileStorageService;
import io.minio.*;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageServiceImpl implements FileStorageService {

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;

    public FileStorageServiceImpl(MinioClient minioClient, MinioConfig minioConfig) {
        this.minioClient = minioClient;
        this.minioConfig = minioConfig;
    }

    @Override
    public String uploadFile(MultipartFile file, String bucketName) {
        try {
            if (!bucketExists(bucketName)) {
                createBucket(bucketName);
            }

            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String objectName = UUID.randomUUID().toString() + extension;

            InputStream inputStream = file.getInputStream();
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(file.getContentType())
                            .build()
            );
            inputStream.close();

            log.info("文件上传成功: bucket={}, object={}", bucketName, objectName);
            return objectName;
        } catch (Exception e) {
            log.error("文件上传失败: {}", e.getMessage(), e);
            throw new RuntimeException("文件上传失败: " + e.getMessage());
        }
    }

    @Override
    public String uploadFile(MultipartFile file) {
        return uploadFile(file, minioConfig.getBucketName());
    }

    @Override
    public byte[] downloadFile(String bucketName, String objectName) {
        try {
            GetObjectResponse response = minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
            return response.readAllBytes();
        } catch (Exception e) {
            log.error("文件下载失败: {}", e.getMessage(), e);
            throw new RuntimeException("文件下载失败: " + e.getMessage());
        }
    }

    @Override
    public void deleteFile(String bucketName, String objectName) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
            log.info("文件删除成功: bucket={}, object={}", bucketName, objectName);
        } catch (Exception e) {
            log.error("文件删除失败: {}", e.getMessage(), e);
            throw new RuntimeException("文件删除失败: " + e.getMessage());
        }
    }

    @Override
    public String getFileUrl(String bucketName, String objectName) {
        return getFileUrl(bucketName, objectName, 24 * 60 * 60);
    }

    @Override
    public String getFileUrl(String bucketName, String objectName, int expirySeconds) {
        try {
            String presignedUrl = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucketName)
                            .object(objectName)
                            .expiry(expirySeconds)
                            .build()
            );
            String publicEndpoint = minioConfig.getPublicEndpoint();
            if (publicEndpoint != null && !publicEndpoint.isBlank()
                    && presignedUrl.startsWith(minioConfig.getEndpoint())) {
                // 容器内网地址替换为浏览器可访问地址；签名校验依赖 Nginx 透传原始 Host
                presignedUrl = publicEndpoint.replaceAll("/+$", "")
                        + presignedUrl.substring(minioConfig.getEndpoint().length());
            }
            log.info("生成预签名URL成功: bucket={}, object={}, url={}", 
                    bucketName, objectName, presignedUrl.substring(0, Math.min(100, presignedUrl.length())) + "...");
            return presignedUrl;
        } catch (Exception e) {
            log.error("生成文件访问URL失败: bucket={}, object={}, error={}", bucketName, objectName, e.getMessage(), e);
            throw new RuntimeException("文件访问URL生成失败，请稍后重试");
        }
    }

    @Override
    public boolean bucketExists(String bucketName) {
        try {
            return minioClient.bucketExists(
                    BucketExistsArgs.builder()
                            .bucket(bucketName)
                            .build()
            );
        } catch (Exception e) {
            log.error("检查Bucket失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public void createBucket(String bucketName) {
        try {
            minioClient.makeBucket(
                    MakeBucketArgs.builder()
                            .bucket(bucketName)
                            .build()
            );
            log.info("Bucket创建成功: {}", bucketName);
        } catch (Exception e) {
            log.error("Bucket创建失败: {}", e.getMessage(), e);
            throw new RuntimeException("Bucket创建失败: " + e.getMessage());
        }
    }

    @Override
    public String calculateMd5(MultipartFile file) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = file.getBytes();
            byte[] digest = md.digest(bytes);
            
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("计算MD5失败: {}", e.getMessage(), e);
            throw new RuntimeException("计算MD5失败: " + e.getMessage());
        }
    }
}
