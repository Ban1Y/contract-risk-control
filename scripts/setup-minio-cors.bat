@echo off
chcp 65001 >nul 2>&1
title MinIO CORS 配置

echo ============================================
echo   MinIO CORS 配置工具
echo ============================================
echo.

REM 设置 MinIO 连接信息
set MINIO_ENDPOINT=localhost:9000
set MINIO_ACCESS_KEY=minioadmin
set MINIO_SECRET_KEY=minioadmin
set BUCKET_NAME=contracts

echo 正在配置 CORS...
echo.

REM 使用 curl 调用 MinIO API 设置 CORS
REM 注意：这需要 MinIO 启用了 S3 兼容 API

curl -X PUT "http://%MINIO_ENDPOINT%/%BUCKET_NAME%?cors" ^
  -H "Content-Type: application/xml" ^
  -u %MINIO_ACCESS_KEY%:%MINIO_SECRET_KEY% ^
  --data-binary "@-" <<EOF
<CORSConfiguration xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
  <CORSRule>
    <AllowedOrigin>*</AllowedOrigin>
    <AllowedMethod>GET</AllowedMethod>
    <AllowedMethod>HEAD</AllowedMethod>
    <AllowedHeader>*</AllowedHeader>
    <ExposeHeader>Content-Type</ExposeHeader>
    <ExposeHeader>Content-Length</ExposeHeader>
    <ExposeHeader>ETag</ExposeHeader>
    <MaxAgeSeconds>3600</MaxAgeSeconds>
  </CORSRule>
</CORSConfiguration>
EOF

echo.
echo ============================================
echo 配置完成！
echo ============================================
echo.
pause
