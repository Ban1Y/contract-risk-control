package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.mapper.InvoiceMapper;
import com.contract.riskcontrol.service.impl.InvoiceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("发票服务测试")
class InvoiceServiceTest {

    @Mock
    private InvoiceMapper invoiceMapper;

    @Mock
    private com.contract.riskcontrol.service.SupplierService supplierService;

    private InvoiceServiceImpl invoiceService;

    private Invoice testInvoice;

    @BeforeEach
    void setUp() {
        invoiceService = new InvoiceServiceImpl(supplierService);
        ReflectionTestUtils.setField(invoiceService, "baseMapper", invoiceMapper);
        
        testInvoice = new Invoice();
        testInvoice.setId(1L);
        testInvoice.setInvoiceNo("INV-2024-001");
        testInvoice.setSupplierId(1L);
        testInvoice.setContractId(1L);
        testInvoice.setAmount(new BigDecimal("45000.00"));
        testInvoice.setTaxAmount(new BigDecimal("5850.00"));
        testInvoice.setTotalAmount(new BigDecimal("50850.00"));
        testInvoice.setInvoiceDate(LocalDate.now());
        testInvoice.setStatus("PENDING");
    }

    @Test
    @DisplayName("根据发票号查询 - 成功")
    void testGetByInvoiceNo() {
        doReturn(testInvoice).when(invoiceMapper).selectOne(any(), anyBoolean());

        Invoice result = invoiceService.getByInvoiceNo("INV-2024-001");

        assertNotNull(result);
        assertEquals("INV-2024-001", result.getInvoiceNo());
        verify(invoiceMapper, times(1)).selectOne(any(), anyBoolean());
    }

    @Test
    @DisplayName("根据供应商ID查询列表")
    void testListBySupplierId() {
        List<Invoice> invoices = Arrays.asList(testInvoice);
        when(invoiceMapper.selectBySupplierId(1L)).thenReturn(invoices);

        List<Invoice> result = invoiceService.listBySupplierId(1L);

        assertNotNull(result);
        assertEquals(1, result.size());
        verify(invoiceMapper, times(1)).selectBySupplierId(1L);
    }

    @Test
    @DisplayName("分页查询 - 无筛选条件")
    void testPageListWithoutFilters() {
        Page<Invoice> mockPage = new Page<>(1, 10);
        mockPage.setRecords(Arrays.asList(testInvoice));
        
        when(invoiceMapper.selectPage(any(), any())).thenReturn(mockPage);

        Page<Invoice> result = invoiceService.pageList(1, 10, null, null, null, null, null, null);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
    }

    @Test
    @DisplayName("更新状态 - 成功")
    void testUpdateStatus() {
        when(invoiceMapper.selectById(1L)).thenReturn(testInvoice);
        when(invoiceMapper.updateById(any())).thenReturn(1);

        boolean result = invoiceService.updateStatus(1L, "APPROVED");

        assertTrue(result);
        verify(invoiceMapper, times(1)).updateById(any());
    }

    @Test
    @DisplayName("更新状态 - 发票不存在")
    void testUpdateStatusNotFound() {
        when(invoiceMapper.selectById(999L)).thenReturn(null);

        boolean result = invoiceService.updateStatus(999L, "APPROVED");

        assertFalse(result);
        verify(invoiceMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("检查发票号是否存在 - 存在")
    void testExistsByInvoiceNoTrue() {
        when(invoiceMapper.selectCount(any())).thenReturn(1L);

        boolean result = invoiceService.existsByInvoiceNo("INV-2024-001");

        assertTrue(result);
    }

    @Test
    @DisplayName("检查发票号是否存在 - 不存在")
    void testExistsByInvoiceNoFalse() {
        when(invoiceMapper.selectCount(any())).thenReturn(0L);

        boolean result = invoiceService.existsByInvoiceNo("INV-NOT-EXIST");

        assertFalse(result);
    }

    @Test
    @DisplayName("创建发票 - 成功")
    void testCreateInvoiceSuccess() {
        when(invoiceMapper.selectCount(any())).thenReturn(0L);
        when(invoiceMapper.insert(any())).thenReturn(1);

        boolean result = invoiceService.createInvoice(testInvoice);

        assertTrue(result);
        verify(invoiceMapper, times(1)).insert(any());
    }

    @Test
    @DisplayName("创建发票 - 发票号已存在")
    void testCreateInvoiceDuplicateInvoiceNo() {
        when(invoiceMapper.selectCount(any())).thenReturn(1L);

        assertThrows(RuntimeException.class, () -> invoiceService.createInvoice(testInvoice));
        verify(invoiceMapper, never()).insert(any());
    }

    @Test
    @DisplayName("根据合同ID查询列表")
    void testListByContractId() {
        List<Invoice> invoices = Arrays.asList(testInvoice);
        when(invoiceMapper.selectByContractId(1L)).thenReturn(invoices);

        List<Invoice> result = invoiceService.listByContractId(1L);

        assertNotNull(result);
        assertEquals(1, result.size());
        verify(invoiceMapper, times(1)).selectByContractId(1L);
    }

    @Test
    @DisplayName("根据状态查询列表")
    void testListByStatus() {
        List<Invoice> invoices = Arrays.asList(testInvoice);
        when(invoiceMapper.selectByStatus("PENDING")).thenReturn(invoices);

        List<Invoice> result = invoiceService.listByStatus("PENDING");

        assertNotNull(result);
        assertEquals(1, result.size());
        verify(invoiceMapper, times(1)).selectByStatus("PENDING");
    }
}
