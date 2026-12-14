package cn.bdqn.sys.mapper;

import cn.bdqn.sys.dto.BillRow;
import cn.bdqn.sys.entity.SmbmsBill;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;

public interface SmbmsBillMapper extends BaseMapper<SmbmsBill> {
    IPage<BillRow> findBills(IPage<BillRow> page, @Param("name") String name,
                              @Param("provider") Long provider, @Param("payment") Integer payment);
}
