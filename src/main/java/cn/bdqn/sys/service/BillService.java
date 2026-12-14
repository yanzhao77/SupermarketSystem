package cn.bdqn.sys.service;

import cn.bdqn.sys.dto.BillRow;
import cn.bdqn.sys.dto.Forms.BillForm;
import cn.bdqn.sys.dto.ListQuery;
import cn.bdqn.sys.entity.SmbmsBill;
import cn.bdqn.sys.mapper.SmbmsBillMapper;
import cn.bdqn.sys.mapper.SmbmsProviderMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BillService {
    private final SmbmsBillMapper bills;
    private final SmbmsProviderMapper providers;

    public IPage<BillRow> search(ListQuery query, Long provider, Integer payment) {
        return bills.findBills(query.page(), Lookup.strip(query.q()), provider, payment);
    }

    public BillForm edit(long id) {
        var row = Lookup.require(bills.selectById(id));
        return new BillForm(row.getBillCode(), row.getProductName(), row.getProductDesc(), row.getProductUnit(),
            row.getProductCount(), row.getTotalPrice(), row.getIsPayment(), row.getProviderId());
    }

    @Transactional
    public void save(Long id, BillForm form, long actor) {
        if (providers.lockId(form.providerId()) == null) throw new BusinessException("请选择有效供应商");
        var now = LocalDateTime.now(ZoneOffset.UTC);
        try {
            if (id == null) {
                bills.insert(new SmbmsBill().setBillCode(form.billCode().strip()).setProductName(form.productName().strip())
                    .setProductDesc(form.productDesc()).setProductUnit(form.productUnit().strip()).setProductCount(form.productCount())
                    .setTotalPrice(form.totalPrice()).setIsPayment(form.isPayment()).setProviderId(form.providerId())
                    .setCreatedBy(actor).setCreationDate(now));
            } else {
                Lookup.require(bills.selectById(id));
                bills.update(Wrappers.<SmbmsBill>lambdaUpdate().eq(SmbmsBill::getId, id)
                    .set(SmbmsBill::getBillCode, form.billCode().strip()).set(SmbmsBill::getProductName, form.productName().strip())
                    .set(SmbmsBill::getProductDesc, form.productDesc()).set(SmbmsBill::getProductUnit, form.productUnit().strip())
                    .set(SmbmsBill::getProductCount, form.productCount()).set(SmbmsBill::getTotalPrice, form.totalPrice())
                    .set(SmbmsBill::getIsPayment, form.isPayment()).set(SmbmsBill::getProviderId, form.providerId())
                    .set(SmbmsBill::getModifyBy, actor).set(SmbmsBill::getModifyDate, now));
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("订单编号已存在");
        }
    }

    @Transactional
    public void delete(long id) {
        if (bills.deleteById(id) != 1) Lookup.require(null);
    }
}
