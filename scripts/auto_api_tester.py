#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
API 自动化冒烟测试脚本
测试 Contract Risk Control 后端接口
"""

import os
import sys
import json
import uuid
import tempfile
from datetime import date, datetime
from typing import Optional, Dict, List, Any

try:
    import requests
except ImportError:
    print("请先安装 requests 库: pip install requests")
    sys.exit(1)


BASE_URL = "http://localhost:8080"
TEST_PREFIX = "AUTO_TEST_"


class TestResult:
    def __init__(self):
        self.results: List[Dict[str, Any]] = []
        self.created_resources: Dict[str, List[Dict]] = {
            "contracts": [],
            "invoices": [],
            "files": []
        }
    
    def add(self, method: str, endpoint: str, status_code: int, 
            success: bool, message: str = "", data: Any = None):
        self.results.append({
            "method": method,
            "endpoint": endpoint,
            "status_code": status_code,
            "success": success,
            "message": message,
            "data": data
        })
    
    def track_resource(self, resource_type: str, resource_id: int, extra: Dict = None):
        self.created_resources[resource_type].append({
            "id": resource_id,
            "extra": extra or {}
        })


class APITester:
    def __init__(self):
        self.result = TestResult()
        self.session = requests.Session()
        self.uploaded_file_url: Optional[str] = None
        self.uploaded_file_name: Optional[str] = None
        self.created_contract_id: Optional[int] = None
        self.created_invoice_id: Optional[int] = None
    
    def create_test_pdf(self) -> str:
        pdf_content = b"""%PDF-1.4
1 0 obj
<<
/Type /Catalog
/Pages 2 0 R
>>
endobj
2 0 obj
<<
/Type /Pages
/Kids [3 0 R]
/Count 1
>>
endobj
3 0 obj
<<
/Type /Page
/Parent 2 0 R
/MediaBox [0 0 612 792]
>>
endobj
xref
0 4
0000000000 65535 f 
0000000009 00000 n 
0000000058 00000 n 
0000000115 00000 n 
trailer
<<
/Size 4
/Root 1 0 R
>>
startxref
190
%%EOF"""
        
        fd, path = tempfile.mkstemp(suffix=".pdf", prefix="test_")
        with os.fdopen(fd, 'wb') as f:
            f.write(pdf_content)
        return path
    
    def test_health(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/health")
            success = resp.status_code == 200
            self.result.add("GET", "/api/health", resp.status_code, success,
                          "健康检查" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/health", 0, False, f"请求异常: {str(e)}")
    
    def test_file_upload(self):
        pdf_path = self.create_test_pdf()
        try:
            with open(pdf_path, 'rb') as f:
                resp = self.session.post(
                    f"{BASE_URL}/api/files/upload",
                    files={"file": ("test_contract.pdf", f, "application/pdf")}
                )
            
            success = resp.status_code == 200
            if success:
                data = resp.json()
                if data.get("code") == 200:
                    self.uploaded_file_url = data["data"]["fileUrl"]
                    self.uploaded_file_name = data["data"]["fileName"]
                    self.result.track_resource("files", 0, {"fileName": self.uploaded_file_name})
            
            self.result.add("POST", "/api/files/upload", resp.status_code, success,
                          "上传普通文件" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("POST", "/api/files/upload", 0, False, f"请求异常: {str(e)}")
        finally:
            if os.path.exists(pdf_path):
                os.remove(pdf_path)
    
    def test_file_upload_contract(self):
        pdf_path = self.create_test_pdf()
        try:
            with open(pdf_path, 'rb') as f:
                resp = self.session.post(
                    f"{BASE_URL}/api/files/upload/contract",
                    files={"file": ("contract.pdf", f, "application/pdf")}
                )
            
            success = resp.status_code == 200
            self.result.add("POST", "/api/files/upload/contract", resp.status_code, success,
                          "上传合同文件" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("POST", "/api/files/upload/contract", 0, False, f"请求异常: {str(e)}")
        finally:
            if os.path.exists(pdf_path):
                os.remove(pdf_path)
    
    def test_contract_create(self):
        contract_no = f"{TEST_PREFIX}{uuid.uuid4().hex[:8].upper()}"
        
        try:
            contract_json = json.dumps({
                "contractNo": contract_no,
                "contractName": f"自动化测试合同_{datetime.now().strftime('%Y%m%d%H%M%S')}",
                "supplierId": 1,
                "contractAmount": 100000.00,
                "singlePaymentLimit": 50000.00,
                "signDate": str(date.today()),
                "expiryDate": "2026-12-31"
            })
            
            files = {
                "contract": ("contract", contract_json, "application/json"),
            }
            
            resp = self.session.post(
                f"{BASE_URL}/api/contracts",
                files=files
            )
            
            success = resp.status_code == 200
            if success:
                data = resp.json()
                if data.get("code") == 200 and data.get("data"):
                    self.created_contract_id = data["data"].get("id")
                    if self.created_contract_id:
                        self.result.track_resource("contracts", self.created_contract_id)
            
            self.result.add("POST", "/api/contracts", resp.status_code, success,
                          f"创建合同 {contract_no}" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("POST", "/api/contracts", 0, False, f"请求异常: {str(e)}")
    
    def test_contract_list(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/contracts")
            success = resp.status_code == 200
            self.result.add("GET", "/api/contracts", resp.status_code, success,
                          "查询合同列表" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/contracts", 0, False, f"请求异常: {str(e)}")
    
    def test_contract_get_by_id(self):
        if not self.created_contract_id:
            self.result.add("GET", "/api/contracts/{id}", 0, False, "跳过: 无已创建的合同ID")
            return
        
        try:
            resp = self.session.get(f"{BASE_URL}/api/contracts/{self.created_contract_id}")
            success = resp.status_code == 200
            self.result.add("GET", f"/api/contracts/{self.created_contract_id}", 
                          resp.status_code, success, "根据ID查询合同" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/contracts/{id}", 0, False, f"请求异常: {str(e)}")
    
    def test_contract_list_by_supplier(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/contracts/supplier/1")
            success = resp.status_code == 200
            self.result.add("GET", "/api/contracts/supplier/{supplierId}", resp.status_code, success,
                          "根据供应商查询合同" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/contracts/supplier/{supplierId}", 0, False, f"请求异常: {str(e)}")
    
    def test_contract_active(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/contracts/active")
            success = resp.status_code == 200
            self.result.add("GET", "/api/contracts/active", resp.status_code, success,
                          "查询有效合同" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/contracts/active", 0, False, f"请求异常: {str(e)}")
    
    def test_contract_expired(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/contracts/expired")
            success = resp.status_code == 200
            self.result.add("GET", "/api/contracts/expired", resp.status_code, success,
                          "查询过期合同" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/contracts/expired", 0, False, f"请求异常: {str(e)}")
    
    def test_contract_update_status(self):
        if not self.created_contract_id:
            self.result.add("PUT", "/api/contracts/{id}/status", 0, False, "跳过: 无已创建的合同ID")
            return
        
        try:
            resp = self.session.put(
                f"{BASE_URL}/api/contracts/{self.created_contract_id}/status",
                params={"status": 1}
            )
            success = resp.status_code == 200
            self.result.add("PUT", f"/api/contracts/{self.created_contract_id}/status",
                          resp.status_code, success, "更新合同状态" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("PUT", "/api/contracts/{id}/status", 0, False, f"请求异常: {str(e)}")
    
    def test_invoice_create(self):
        invoice_no = f"{TEST_PREFIX}{uuid.uuid4().hex[:8].upper()}"
        payload = {
            "invoiceNo": invoice_no,
            "supplierId": 1,
            "contractId": self.created_contract_id,
            "amount": 50000.00,
            "taxAmount": 6500.00,
            "invoiceDate": str(date.today()),
            "invoiceType": "增值税专用发票"
        }
        
        try:
            resp = self.session.post(
                f"{BASE_URL}/api/invoices",
                json=payload,
                headers={"Content-Type": "application/json"}
            )
            
            success = resp.status_code == 200
            if success:
                data = resp.json()
                if data.get("code") == 200 and data.get("data"):
                    self.created_invoice_id = data["data"].get("id")
                    if self.created_invoice_id:
                        self.result.track_resource("invoices", self.created_invoice_id)
            
            self.result.add("POST", "/api/invoices", resp.status_code, success,
                          f"创建发票 {invoice_no}" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("POST", "/api/invoices", 0, False, f"请求异常: {str(e)}")
    
    def test_invoice_list(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/invoices")
            success = resp.status_code == 200
            self.result.add("GET", "/api/invoices", resp.status_code, success,
                          "查询发票列表" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/invoices", 0, False, f"请求异常: {str(e)}")
    
    def test_invoice_get_by_id(self):
        if not self.created_invoice_id:
            self.result.add("GET", "/api/invoices/{id}", 0, False, "跳过: 无已创建的发票ID")
            return
        
        try:
            resp = self.session.get(f"{BASE_URL}/api/invoices/{self.created_invoice_id}")
            success = resp.status_code == 200
            self.result.add("GET", f"/api/invoices/{self.created_invoice_id}",
                          resp.status_code, success, "根据ID查询发票" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/invoices/{id}", 0, False, f"请求异常: {str(e)}")
    
    def test_invoice_list_by_supplier(self):
        try:
            resp = self.session.get(f"{BASE_URL}/api/invoices/supplier/1")
            success = resp.status_code == 200
            self.result.add("GET", "/api/invoices/supplier/{supplierId}", resp.status_code, success,
                          "根据供应商查询发票" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/invoices/supplier/{supplierId}", 0, False, f"请求异常: {str(e)}")
    
    def test_invoice_list_by_contract(self):
        if not self.created_contract_id:
            self.result.add("GET", "/api/invoices/contract/{contractId}", 0, False, "跳过: 无已创建的合同ID")
            return
        
        try:
            resp = self.session.get(f"{BASE_URL}/api/invoices/contract/{self.created_contract_id}")
            success = resp.status_code == 200
            self.result.add("GET", f"/api/invoices/contract/{self.created_contract_id}",
                          resp.status_code, success, "根据合同查询发票" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("GET", "/api/invoices/contract/{contractId}", 0, False, f"请求异常: {str(e)}")
    
    def test_invoice_update_status(self):
        if not self.created_invoice_id:
            self.result.add("PUT", "/api/invoices/{id}/status", 0, False, "跳过: 无已创建的发票ID")
            return
        
        try:
            resp = self.session.put(
                f"{BASE_URL}/api/invoices/{self.created_invoice_id}/status",
                params={"status": "APPROVED"}
            )
            success = resp.status_code == 200
            self.result.add("PUT", f"/api/invoices/{self.created_invoice_id}/status",
                          resp.status_code, success, "更新发票状态" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("PUT", "/api/invoices/{id}/status", 0, False, f"请求异常: {str(e)}")
    
    def test_risk_analyze(self):
        if not self.created_invoice_id or not self.created_contract_id:
            self.result.add("POST", "/api/risk/analyze", 0, False, "跳过: 无发票或合同ID")
            return
        
        try:
            resp = self.session.post(
                f"{BASE_URL}/api/risk/analyze",
                params={
                    "invoiceId": self.created_invoice_id,
                    "contractId": self.created_contract_id
                }
            )
            success = resp.status_code == 200
            self.result.add("POST", "/api/risk/analyze", resp.status_code, success,
                          "风控分析" + ("成功" if success else "失败"))
        except Exception as e:
            self.result.add("POST", "/api/risk/analyze", 0, False, f"请求异常: {str(e)}")
    
    def cleanup(self):
        print("\n" + "=" * 60)
        print("清理测试数据...")
        print("=" * 60)
        
        if self.created_invoice_id:
            try:
                resp = self.session.delete(f"{BASE_URL}/api/invoices/{self.created_invoice_id}")
                print(f"[清理] 删除发票 ID={self.created_invoice_id}: {'成功' if resp.status_code == 200 else '失败'}")
            except Exception as e:
                print(f"[清理] 删除发票异常: {e}")
        
        if self.created_contract_id:
            try:
                resp = self.session.delete(f"{BASE_URL}/api/contracts/{self.created_contract_id}")
                print(f"[清理] 删除合同 ID={self.created_contract_id}: {'成功' if resp.status_code == 200 else '失败'}")
            except Exception as e:
                print(f"[清理] 删除合同异常: {e}")
        
        if self.uploaded_file_name:
            try:
                resp = self.session.delete(
                    f"{BASE_URL}/api/files",
                    params={"bucketName": "contracts", "objectName": self.uploaded_file_name}
                )
                print(f"[清理] 删除文件 {self.uploaded_file_name}: {'成功' if resp.status_code == 200 else '失败'}")
            except Exception as e:
                print(f"[清理] 删除文件异常: {e}")
    
    def run_all_tests(self):
        print("=" * 60)
        print("Contract Risk Control API 冒烟测试")
        print(f"测试时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
        print(f"目标服务: {BASE_URL}")
        print("=" * 60)
        
        print("\n[1/6] 健康检查...")
        self.test_health()
        
        print("[2/6] 文件上传测试...")
        self.test_file_upload()
        self.test_file_upload_contract()
        
        print("[3/6] 合同接口测试...")
        self.test_contract_create()
        self.test_contract_list()
        self.test_contract_get_by_id()
        self.test_contract_list_by_supplier()
        self.test_contract_active()
        self.test_contract_expired()
        self.test_contract_update_status()
        
        print("[4/6] 发票接口测试...")
        self.test_invoice_create()
        self.test_invoice_list()
        self.test_invoice_get_by_id()
        self.test_invoice_list_by_supplier()
        self.test_invoice_list_by_contract()
        self.test_invoice_update_status()
        
        print("[5/6] 风控分析测试...")
        self.test_risk_analyze()
        
        print("[6/6] 清理测试数据...")
        self.cleanup()
        
        return self.generate_report()
    
    def generate_report(self) -> str:
        total = len(self.result.results)
        passed = sum(1 for r in self.result.results if r["success"])
        failed = total - passed
        
        report = []
        report.append("\n" + "=" * 60)
        report.append("测试报告")
        report.append("=" * 60)
        report.append(f"\n**总计**: {total} 个测试")
        report.append(f"**通过**: {passed} 个")
        report.append(f"**失败**: {failed} 个")
        report.append(f"**通过率**: {(passed/total*100):.1f}%" if total > 0 else "**通过率**: N/A")
        
        report.append("\n---\n")
        report.append("## 接口测试结果\n")
        report.append("| 方法 | 端点 | 状态码 | 结果 | 说明 |")
        report.append("|------|------|--------|------|------|")
        
        for r in self.result.results:
            status_emoji = "✅" if r["success"] else "❌"
            status_code = r["status_code"] if r["status_code"] > 0 else "ERR"
            report.append(f"| {r['method']} | `{r['endpoint']}` | {status_code} | {status_emoji} | {r['message']} |")
        
        report.append("\n---\n")
        if failed == 0:
            report.append("🎉 **所有测试通过！**")
        else:
            report.append(f"⚠️ **有 {failed} 个测试失败。**")
            
            failed_403 = [r for r in self.result.results if r["status_code"] == 403]
            if failed_403:
                report.append("\n### 403 错误分析")
                report.append("以下接口返回 403 Forbidden，可能原因：")
                report.append("1. **后端服务未重启** - SecurityConfig 修改后需要重启服务")
                report.append("2. **数据库表不存在** - 请确保已执行 `scripts/init-database.sql` 初始化数据库")
                report.append("3. **Spring Security 配置问题** - 检查 SecurityConfig 是否正确加载")
                report.append("\n**建议操作**: 重启 Java 后端服务后重新运行测试")
        
        return "\n".join(report)


def main():
    tester = APITester()
    report = tester.run_all_tests()
    print(report)


if __name__ == "__main__":
    main()
