package cn.bdqn.sys.mapper;

import cn.bdqn.sys.entity.SmbmsUser;
import cn.bdqn.sys.dto.UserListRow;
import com.baomidou.mybatisplus.core.metadata.IPage;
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
public interface SmbmsUserMapper extends BaseMapper<SmbmsUser> {
    @Select("SELECT id, password_hash AS passwordHash FROM smbms_user WHERE id = #{id} FOR UPDATE")
    SmbmsUser lockById(@Param("id") long id);

    IPage<UserListRow> findUsers(IPage<UserListRow> page, @Param("name") String name,
                                 @Param("role") Long role);

}
