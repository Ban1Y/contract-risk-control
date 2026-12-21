package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.Reimbursement;

public interface ReimbursementService extends IService<Reimbursement> {

    Page<Reimbursement> pageList(int pageNum, int pageSize, String status, String reimbursementNo);

    Reimbursement createReimbursement(Reimbursement reimbursement);

    /**
     * 审批报销单：PENDING/APPROVED/REJECTED，记录审批人与审批时间。
     */
    boolean review(Long id, String status, String reviewer);

    boolean existsByReimbursementNo(String reimbursementNo);
}
