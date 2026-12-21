package com.contract.riskcontrol.integration;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 真实链路集成测试：Testcontainers 启动 MySQL 与 MinIO，
 * 由 Flyway 自动建表，覆盖「登录 → 建供应商 → 上传合同 → 列表联查/筛选排序 → 删除清理文件 → 登出令牌失效」。
 * <p>
 * 运行方式：mvn -Pintegration verify（需要 Docker 正在运行）。
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ContractFlowIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("contract_risk_control")
            .withUsername("test")
            .withPassword("test");

    @Container
    static final GenericContainer<?> MINIO = new GenericContainer<>("minio/minio:latest")
            .withEnv("MINIO_ROOT_USER", "minioadmin")
            .withEnv("MINIO_ROOT_PASSWORD", "minioadmin")
            .withCommand("server", "/data")
            .withExposedPorts(9000)
            .waitingFor(Wait.forHttp("/minio/health/live").forPort(9000));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("minio.endpoint",
                () -> "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000));
        registry.add("minio.access-key", () -> "minioadmin");
        registry.add("minio.secret-key", () -> "minioadmin");
        registry.add("minio.bucket-name", () -> "contracts");
        registry.add("python.service.url", () -> "http://localhost:1");
        registry.add("app.cors.allowed-origins", () -> "http://localhost:5173");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private MinioClient minioClient;

    private static String token;
    private static Long supplierId;
    private static Long contractId;

    @Test
    @Order(1)
    void loginWithSeededAdmin() {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/auth/login", Map.of("username", "admin", "password", "123456"), Map.class);

        Map<String, Object> data = dataOf(response);
        token = (String) data.get("token");
        assertNotNull(token, "登录应返回 JWT");
    }

    @Test
    @Order(2)
    void createSupplier() {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/suppliers", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "supplierName", "集成测试供应商",
                        "taxNo", "TAX-IT-0001",
                        "creditScore", 88
                ), jsonHeaders()),
                Map.class);

        Map<String, Object> data = dataOf(response);
        supplierId = ((Number) data.get("id")).longValue();
        assertEquals("集成测试供应商", data.get("supplierName"));
    }

    @Test
    @Order(3)
    void createContractWithPdf() {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        HttpHeaders contractHeaders = new HttpHeaders();
        contractHeaders.setContentType(MediaType.APPLICATION_JSON);
        body.add("contract", new HttpEntity<>(Map.of(
                "contractNo", "CT-IT-0001",
                "contractName", "集成测试合同",
                "supplierId", supplierId,
                "contractAmount", 100000,
                "singlePaymentLimit", 50000
        ), contractHeaders));

        ByteArrayResource pdf = new ByteArrayResource(minimalPdf()) {
            @Override
            public String getFilename() {
                return "integration-test.pdf";
            }
        };
        body.add("file", pdf);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(token);

        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/contracts", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);

        Map<String, Object> data = dataOf(response);
        contractId = ((Number) data.get("id")).longValue();
        assertNotNull(data.get("fileUrl"), "上传后应保存对象名");
        assertEquals(1L, countMinioObjects(), "MinIO 中应存在 1 个合同对象");
    }

    @Test
    @Order(4)
    void listContractsSupportsSupplierJoinFilterAndSort() {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/contracts?pageNum=1&pageSize=10&status=1&sortField=contractAmount&sortOrder=desc",
                HttpMethod.GET, new HttpEntity<>(jsonHeaders()), Map.class);

        Map<String, Object> page = dataOf(response);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.get("records");
        assertFalse(records.isEmpty(), "状态=1 的合同应可查询到");
        Map<String, Object> first = records.get(0);
        assertEquals("集成测试供应商", first.get("supplierName"), "列表应联查供应商名称");
        assertEquals("CT-IT-0001", first.get("contractNo"));
    }

    @Test
    @Order(5)
    void invoiceReviewFlow() {
        Long approvedInvoiceId = createInvoice("INV-IT-0001");
        ResponseEntity<Map> approve = restTemplate.exchange(
                "/api/invoices/" + approvedInvoiceId + "/status?status=APPROVED",
                HttpMethod.PUT, new HttpEntity<>(jsonHeaders()), Map.class);
        assertEquals(HttpStatus.OK, approve.getStatusCode());
        assertEquals(200, ((Number) approve.getBody().get("code")).intValue());

        Map<String, Object> approved = findInvoice("INV-IT-0001", "APPROVED");
        assertEquals("admin", approved.get("reviewedBy"));
        assertNotNull(approved.get("reviewedAt"));

        Long rejectedInvoiceId = createInvoice("INV-IT-0002");
        ResponseEntity<Map> missingReason = restTemplate.exchange(
                "/api/invoices/" + rejectedInvoiceId + "/status?status=REJECTED",
                HttpMethod.PUT, new HttpEntity<>(jsonHeaders()), Map.class);
        assertEquals(400, ((Number) missingReason.getBody().get("code")).intValue(),
                "拒绝时必须填写拒绝原因");

        ResponseEntity<Map> reject = restTemplate.exchange(
                "/api/invoices/" + rejectedInvoiceId + "/status?status=REJECTED&rejectReason=AMOUNT_MISMATCH",
                HttpMethod.PUT, new HttpEntity<>(jsonHeaders()), Map.class);
        assertEquals(200, ((Number) reject.getBody().get("code")).intValue());

        Map<String, Object> rejected = findInvoice("INV-IT-0002", "REJECTED");
        assertEquals("AMOUNT_MISMATCH", rejected.get("rejectReason"));
    }

    private Long createInvoice(String invoiceNo) {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/invoices", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "invoiceNo", invoiceNo,
                        "supplierId", supplierId,
                        "contractId", contractId,
                        "amount", 40000,
                        "taxAmount", 5085,
                        "invoiceDate", "2026-12-14",
                        "invoiceType", "增值税专用发票"
                ), jsonHeaders()),
                Map.class);
        return ((Number) dataOf(response).get("id")).longValue();
    }

    private Map<String, Object> findInvoice(String invoiceNo, String status) {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/invoices?pageNum=1&pageSize=20&status=" + status,
                HttpMethod.GET, new HttpEntity<>(jsonHeaders()), Map.class);
        Map<String, Object> page = dataOf(response);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.get("records");
        return records.stream()
                .filter(record -> invoiceNo.equals(record.get("invoiceNo")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未查询到发票: " + invoiceNo));
    }

    @Test
    @Order(6)
    void deleteContractCleansMinioObject() throws Exception {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/contracts/" + contractId, HttpMethod.DELETE,
                new HttpEntity<>(jsonHeaders()), Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(countMinioObjects() == 0L, "删除合同后 MinIO 对象应被清理");
    }

    @Test
    @Order(7)
    void logoutInvalidatesToken() {
        restTemplate.exchange(
                "/api/auth/logout", HttpMethod.POST, new HttpEntity<>(jsonHeaders()), Map.class);

        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/contracts?pageNum=1&pageSize=10", HttpMethod.GET,
                new HttpEntity<>(jsonHeaders()), Map.class);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode(), "登出后令牌应立即失效");
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return headers;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> dataOf(ResponseEntity<Map> response) {
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        Object data = response.getBody().get("data");
        assertNotNull(data, "业务响应 data 不应为空");
        return (Map<String, Object>) data;
    }

    private long countMinioObjects() {
        long count = 0;
        Iterable<Result<Item>> items = minioClient.listObjects(
                ListObjectsArgs.builder().bucket("contracts").recursive(true).build());
        for (Result<Item> item : items) {
            try {
                item.get();
                count++;
            } catch (Exception e) {
                throw new IllegalStateException("列举 MinIO 对象失败", e);
            }
        }
        return count;
    }

    private byte[] minimalPdf() {
        String pdf = """
                %PDF-1.4
                1 0 obj
                << /Type /Catalog /Pages 2 0 R >>
                endobj
                2 0 obj
                << /Type /Pages /Kids [3 0 R] /Count 1 >>
                endobj
                3 0 obj
                << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>
                endobj
                trailer
                << /Size 4 /Root 1 0 R >>
                %%EOF
                """;
        return pdf.getBytes(StandardCharsets.US_ASCII);
    }
}
