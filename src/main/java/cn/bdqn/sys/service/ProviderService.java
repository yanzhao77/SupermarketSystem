package cn.bdqn.sys.service;

import cn.bdqn.sys.dto.Forms.ProviderForm;
import cn.bdqn.sys.dto.ListQuery;
import cn.bdqn.sys.entity.SmbmsBill;
import cn.bdqn.sys.entity.SmbmsProvider;
import cn.bdqn.sys.mapper.SmbmsBillMapper;
import cn.bdqn.sys.mapper.SmbmsProviderMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProviderService {
    private final SmbmsProviderMapper providers;
    private final SmbmsBillMapper bills;

    public IPage<SmbmsProvider> search(ListQuery query) {
        String name = Lookup.strip(query.q());
        return providers.selectPage(query.page(), Wrappers.<SmbmsProvider>lambdaQuery()
            .like(!name.isEmpty(), SmbmsProvider::getProName, name).orderByAsc(SmbmsProvider::getId));
    }

    public List<SmbmsProvider> choices() {
        return providers.selectList(Wrappers.<SmbmsProvider>lambdaQuery()
            .select(SmbmsProvider::getId, SmbmsProvider::getProName)
            .orderByAsc(SmbmsProvider::getProName, SmbmsProvider::getId));
    }

    public ProviderForm edit(long id) {
        var row = Lookup.require(providers.selectById(id));
        return new ProviderForm(row.getProCode(), row.getProName(), row.getProDesc(), row.getProContact(),
            row.getProPhone(), row.getProAddress(), row.getProFax());
    }

    @Transactional
    public void save(Long id, ProviderForm form, long actor) {
        var now = LocalDateTime.now(ZoneOffset.UTC);
        try {
            if (id == null) {
                providers.insert(new SmbmsProvider().setProCode(form.proCode().strip()).setProName(form.proName().strip())
                    .setProDesc(form.proDesc()).setProContact(form.proContact()).setProPhone(form.proPhone())
                    .setProAddress(form.proAddress()).setProFax(form.proFax()).setCreatedBy(actor).setCreationDate(now));
            } else {
                Lookup.require(providers.lockId(id));
                providers.update(Wrappers.<SmbmsProvider>lambdaUpdate().eq(SmbmsProvider::getId, id)
                    .set(SmbmsProvider::getProCode, form.proCode().strip()).set(SmbmsProvider::getProName, form.proName().strip())
                    .set(SmbmsProvider::getProDesc, form.proDesc()).set(SmbmsProvider::getProContact, form.proContact())
                    .set(SmbmsProvider::getProPhone, form.proPhone()).set(SmbmsProvider::getProAddress, form.proAddress())
                    .set(SmbmsProvider::getProFax, form.proFax()).set(SmbmsProvider::getModifyBy, actor)
                    .set(SmbmsProvider::getModifyDate, now));
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("供应商编码已存在");
        }
    }

    @Transactional
    public void delete(long id) {
        Lookup.require(providers.lockId(id));
        if (bills.exists(Wrappers.<SmbmsBill>lambdaQuery().eq(SmbmsBill::getProviderId, id))) {
            throw new BusinessException("供应商仍有关联订单，不能删除");
        }
        providers.deleteById(id);
    }
}
