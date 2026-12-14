package cn.bdqn.sys.dto;

import java.math.BigDecimal;

public record BillRow(Long id, String billCode, String productName, BigDecimal productCount,
                      String productUnit, BigDecimal totalPrice, Integer isPayment, String providerName) {}
