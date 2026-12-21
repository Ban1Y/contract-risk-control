package com.contract.riskcontrol.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.entity.RiskRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RiskRecordMapper extends BaseMapper<RiskRecord> {

    @Select("""
            <script>
            SELECT r.id, r.invoice_id, r.contract_id, r.is_match, r.risk_level,
                   r.risk_description, r.contract_amount, r.invoice_amount, r.created_at,
                   i.invoice_no, c.contract_name
            FROM t_risk_record r
            LEFT JOIN t_invoice i ON i.id = r.invoice_id
            LEFT JOIN t_contract c ON c.id = r.contract_id
            <where>
                <if test="riskLevel != null and riskLevel != ''">
                    r.risk_level = #{riskLevel}
                </if>
            </where>
            ORDER BY r.created_at DESC, r.id DESC
            </script>
            """)
    Page<RiskRecordVO> selectRecordPage(Page<RiskRecordVO> page, @Param("riskLevel") String riskLevel);
}
