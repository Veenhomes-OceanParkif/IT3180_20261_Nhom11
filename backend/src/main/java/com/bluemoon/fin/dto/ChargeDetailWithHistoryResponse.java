package com.bluemoon.fin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Chi tiết nghĩa vụ thu kèm toàn bộ lịch sử giao dịch (bao gồm cả VOIDED) – UC-FIN-007 bước 5.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeDetailWithHistoryResponse {
    private HouseholdChargeResponse charge;
    private List<PaymentTransactionResponse> transactions;
}
