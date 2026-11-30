package com.contract.riskcontrol.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.contract.riskcontrol.entity.Invoice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface InvoiceMapper extends BaseMapper<Invoice> {

    @Select("SELECT * FROM t_invoice WHERE supplier_id = #{supplierId} AND deleted = 0")
    List<Invoice> selectBySupplierId(@Param("supplierId") Long supplierId);

    @Select("SELECT * FROM t_invoice WHERE contract_id = #{contractId} AND deleted = 0")
    List<Invoice> selectByContractId(@Param("contractId") Long contractId);

    @Select("SELECT * FROM t_invoice WHERE status = #{status} AND deleted = 0")
    List<Invoice> selectByStatus(@Param("status") String status);
}
