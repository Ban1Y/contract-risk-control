"""
MinIO CORS 配置脚本
使用 MinIO Python SDK 配置存储桶 CORS 策略
"""

import requests
from xml.etree.ElementTree import Element, SubElement, tostring

MINIO_ENDPOINT = "localhost:9000"
MINIO_ACCESS_KEY = "minioadmin"
MINIO_SECRET_KEY = "minioadmin"
BUCKET_NAME = "contracts"

def setup_cors():
    """配置 MinIO 存储桶 CORS"""
    
    cors_xml = Element('CORSConfiguration')
    cors_xml.set('xmlns', 'http://s3.amazonaws.com/doc/2006-03-01/')
    
    cors_rule = SubElement(cors_xml, 'CORSRule')
    
    allowed_origin = SubElement(cors_rule, 'AllowedOrigin')
    allowed_origin.text = '*'
    
    for method in ['GET', 'HEAD']:
        allowed_method = SubElement(cors_rule, 'AllowedMethod')
        allowed_method.text = method
    
    allowed_header = SubElement(cors_rule, 'AllowedHeader')
    allowed_header.text = '*'
    
    for header in ['Content-Type', 'Content-Length', 'ETag']:
        expose_header = SubElement(cors_rule, 'ExposeHeader')
        expose_header.text = header
    
    max_age = SubElement(cors_rule, 'MaxAgeSeconds')
    max_age.text = '3600'
    
    xml_str = tostring(cors_xml, encoding='unicode')
    
    url = f"http://{MINIO_ENDPOINT}/{BUCKET_NAME}?cors"
    
    print("=" * 50)
    print("  MinIO CORS 配置工具")
    print("=" * 50)
    print()
    print(f"Endpoint: {MINIO_ENDPOINT}")
    print(f"Bucket: {BUCKET_NAME}")
    print()
    
    try:
        response = requests.put(
            url,
            auth=(MINIO_ACCESS_KEY, MINIO_SECRET_KEY),
            headers={'Content-Type': 'application/xml'},
            data=xml_str
        )
        
        if response.status_code in [200, 204]:
            print("[成功] CORS 配置已应用！")
            print()
            print("CORS 配置内容:")
            print("-" * 40)
            print("Allowed Origins: *")
            print("Allowed Methods: GET, HEAD")
            print("Allowed Headers: *")
            print("Expose Headers: Content-Type, Content-Length, ETag")
            print("Max Age: 3600 seconds")
            print("-" * 40)
        else:
            print(f"[错误] CORS 配置失败")
            print(f"状态码: {response.status_code}")
            print(f"响应: {response.text}")
            
    except Exception as e:
        print(f"[错误] 连接失败: {e}")
    
    print()
    print("=" * 50)

if __name__ == "__main__":
    setup_cors()
    input("按回车键退出...")
