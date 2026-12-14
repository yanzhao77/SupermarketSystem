package cn.bdqn.sys.mapper;

import cn.bdqn.sys.entity.SmbmsProvider;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author yanzhao
 * @since 2019-01-27
 */
public interface SmbmsProviderMapper extends BaseMapper<SmbmsProvider> {
    @Select("SELECT id FROM smbms_provider WHERE id = #{id} FOR UPDATE")
    Long lockId(@Param("id") long id);

}
