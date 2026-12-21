package com.contract.riskcontrol.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    String uploadFile(MultipartFile file, String bucketName);

    String uploadFile(MultipartFile file);

    byte[] downloadFile(String bucketName, String objectName);

    void deleteFile(String bucketName, String objectName);

    String getFileUrl(String bucketName, String objectName);

    /**
     * 生成指定有效期的预签名 URL，供内部服务间调用时使用短签名。
     */
    String getFileUrl(String bucketName, String objectName, int expirySeconds);

    boolean bucketExists(String bucketName);

    void createBucket(String bucketName);

    String calculateMd5(MultipartFile file);
}
