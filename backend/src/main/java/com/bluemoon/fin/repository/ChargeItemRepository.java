package com.bluemoon.fin.repository;

import com.bluemoon.fin.entity.ChargeItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ChargeItemRepository extends JpaRepository<ChargeItem, Long> {

    List<ChargeItem> findByChargeIdInOrderByChargeIdAscPlateNumberAsc(Collection<Long> chargeIds);

    List<ChargeItem> findByChargeIdOrderByPlateNumberAsc(Long chargeId);
}
