#!/bin/bash
# MinIO Bucket 初始化脚本
# 需要先安装 mc (MinIO Client)

# 配置 MinIO 别名
mc alias set local http://localhost:9000 minioadmin minioadmin

# 创建 contracts bucket（如果不存在）
mc mb local/contracts --ignore-existing

# 设置 bucket 策略为私有（默认）
mc anonymous set none local/contracts

echo "MinIO bucket 'contracts' 创建成功并保持私有状态！"

# 配置 CORS（允许前端跨域访问预签名 URL）
echo "正在配置 CORS..."

cat > /tmp/cors.json << 'EOF'
{
  "CORSRules": [
    {
      "AllowedOrigins": ["*"],
      "AllowedMethods": ["GET", "HEAD"],
      "AllowedHeaders": ["*"],
      "ExposeHeaders": ["Content-Type", "Content-Length", "ETag"],
      "MaxAgeSeconds": 3600
    }
  ]
}
EOF

mc cors set /tmp/cors.json local/contracts

echo "CORS 配置完成！"

# 验证配置
echo ""
echo "Bucket 策略:"
mc anonymous get local/contracts

echo ""
echo "CORS 配置:"
mc cors get local/contracts

echo ""
echo "Bucket 文件列表:"
mc ls local/contracts
