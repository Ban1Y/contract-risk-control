package com.contract.riskcontrol.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    String uploadFile(MultipartFile file, String bucketName);

    String uploadFile(MultipartFile file);

    byte[] downloadFile(String bucketName, String objectName);

    void deleteFile(String bucketName, String objectName);

    String getFileUrl(String bucketName, String objectName);

    boolean bucketExists(String bucketName);

    void createBucket(String bucketName);

    String calculateMd5(MultipartFile file);
}
