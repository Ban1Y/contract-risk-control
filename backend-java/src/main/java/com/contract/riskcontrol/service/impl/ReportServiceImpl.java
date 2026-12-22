package com.contract.riskcontrol.service.impl;

import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.service.ReimbursementService;
import com.contract.riskcontrol.service.ReportService;
import com.contract.riskcontrol.service.RiskRecordService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ReportServiceImpl implements ReportService {

    private static final int EXPORT_LIMIT = 5000;
    private static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String BOM = "\uFEFF";

    private final InvoiceService invoiceService;
    private final ContractService contractService;
    private final ReimbursementService reimbursementService;
    private final RiskRecordService riskRecordService;

    public ReportServiceImpl(InvoiceService invoiceService,
                             ContractService contractService,
                             ReimbursementService reimbursementService,
                             RiskRecordService riskRecordService) {
        this.invoiceService = invoiceService;
        this.contractService = contractService;
        this.reimbursementService = reimbursementService;
        this.riskRecordService = riskRecordService;
    }

    @Override
    public byte[] exportCsv(String type, String status) {
        String normalized = type == null ? "" : type.trim().toLowerCase();
        StringBuilder csv = new StringBuilder(BOM);
        switch (normalized) {
            case "invoices" -> appendInvoices(csv, status);
            case "contracts" -> appendContracts(csv, status);
            case "reimbursements" -> appendReimbursements(csv, status);
            case "risk" -> appendRiskRecords(csv, status);
            default -> throw new BusinessException(400,
                    "不支持的报表类型: " + type + "，可选 invoices/contracts/reimbursements/risk");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void appendInvoices(StringBuilder csv, String status) {
        appendRow(csv, "发票号码", "供应商", "发票类型", "不含税金额", "税额", "价税合计",
                "开票日期", "状态", "拒绝原因", "审核人", "审核时间", "创建时间");
        List<Invoice> records = invoiceService.pageList(1, EXPORT_LIMIT, null,
                trimToNull(status), null, null, "createdAt", "desc").getRecords();
        for (Invoice invoice : records) {
            appendRow(csv,
                    invoice.getInvoiceNo(),
                    invoice.getSupplierName(),
                    invoice.getInvoiceType(),
                    money(invoice.getAmount()),
                    money(invoice.getTaxAmount()),
                    money(invoice.getTotalAmount()),
                    date(invoice.getInvoiceDate()),
                    invoice.getStatus(),
                    invoice.getRejectReason(),
                    invoice.getReviewedBy(),
                    dateTime(invoice.getReviewedAt()),
                    dateTime(invoice.getCreatedAt()));
        }
    }

    private void appendContracts(StringBuilder csv, String status) {
        appendRow(csv, "合同编号", "合同名称", "供应商", "合同总金额", "单次付款上限",
                "签订日期", "到期日期", "状态", "创建时间");
        Integer statusValue = null;
        if (StringUtils.hasText(status)) {
            try {
                statusValue = Integer.parseInt(status.trim());
            } catch (NumberFormatException ignored) {
                // 非 0/1 时忽略状态筛选
            }
        }
        List<Contract> records = contractService.pageList(1, EXPORT_LIMIT, null, null, null,
                statusValue, "createdAt", "desc").getRecords();
        for (Contract contract : records) {
            appendRow(csv,
                    contract.getContractNo(),
                    contract.getContractName(),
                    contract.getSupplierName(),
                    money(contract.getContractAmount()),
                    money(contract.getSinglePaymentLimit()),
                    date(contract.getSignDate()),
                    date(contract.getExpiryDate()),
                    Integer.valueOf(1).equals(contract.getStatus()) ? "生效" : "失效",
                    dateTime(contract.getCreatedAt()));
        }
    }

    private void appendReimbursements(StringBuilder csv, String status) {
        appendRow(csv, "报销单号", "关联发票号", "申请人", "部门", "报销金额",
                "状态", "审批人", "审批时间", "报销说明", "创建时间");
        List<Reimbursement> records = reimbursementService.pageList(1, EXPORT_LIMIT,
                trimToNull(status), null).getRecords();
        for (Reimbursement reimbursement : records) {
            appendRow(csv,
                    reimbursement.getReimbursementNo(),
                    reimbursement.getInvoiceNo(),
                    reimbursement.getApplicantName(),
                    reimbursement.getDepartment(),
                    money(reimbursement.getAmount()),
                    reimbursement.getStatus(),
                    reimbursement.getApprovedBy(),
                    dateTime(reimbursement.getApprovedAt()),
                    reimbursement.getDescription(),
                    dateTime(reimbursement.getCreatedAt()));
        }
    }

    private void appendRiskRecords(StringBuilder csv, String status) {
        appendRow(csv, "记录ID", "发票ID", "发票号码", "合同ID", "合同名称", "是否匹配",
                "风险等级", "风险描述", "发票金额", "合同限额", "审查时间");
        List<RiskRecordVO> records = riskRecordService.pageRecords(1, EXPORT_LIMIT, trimToNull(status)).getRecords();
        for (RiskRecordVO record : records) {
            appendRow(csv,
                    record.getId() == null ? null : String.valueOf(record.getId()),
                    record.getInvoiceId() == null ? null : String.valueOf(record.getInvoiceId()),
                    record.getInvoiceNo(),
                    record.getContractId() == null ? null : String.valueOf(record.getContractId()),
                    record.getContractName(),
                    Integer.valueOf(1).equals(record.getIsMatch()) ? "匹配" : "不匹配",
                    record.getRiskLevel(),
                    record.getRiskDescription(),
                    money(record.getInvoiceAmount()),
                    money(record.getContractAmount()),
                    dateTime(record.getCreatedAt()));
        }
    }

    private void appendRow(StringBuilder csv, String... values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(escape(values[i]));
        }
        csv.append("\r\n");
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        String text = value;
        // 防止表格公式注入：以 = + - @ 开头的文本前加单引号
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private String money(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private String date(LocalDate value) {
        return value == null ? "" : value.toString();
    }

    private String dateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DATETIME_FORMAT);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
