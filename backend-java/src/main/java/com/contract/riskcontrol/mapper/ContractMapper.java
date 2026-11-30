package com.contract.riskcontrol.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.contract.riskcontrol.entity.Contract;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ContractMapper extends BaseMapper<Contract> {

    @Select("SELECT * FROM t_contract WHERE supplier_id = #{supplierId} AND deleted = 0 ORDER BY created_at DESC")
    List<Contract> selectBySupplierId(@Param("supplierId") Long supplierId);

    @Select("SELECT * FROM t_contract WHERE status = 1 AND expiry_date >= CURDATE() AND deleted = 0")
    List<Contract> selectActiveContracts();

    @Select("SELECT * FROM t_contract WHERE status = 1 AND expiry_date < CURDATE() AND deleted = 0")
    List<Contract> selectExpiredContracts();
}
