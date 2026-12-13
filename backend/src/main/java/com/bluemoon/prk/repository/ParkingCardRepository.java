package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.ParkingCard;
import com.bluemoon.prk.entity.ParkingCardStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;

/**
 * EN: Database access for parking cards.
 * VI: Truy cập CSDL cho thẻ xe.
 */
public interface ParkingCardRepository extends JpaRepository<ParkingCard, Long> {

    @Query("""
            select c from ParkingCard c
            where (:vehicleId is null or c.vehicleId = :vehicleId)
              and (:registrationId is null or c.registrationId = :registrationId)
              and (:status is null or c.status = :status)
              and (:cardNumber is null or upper(c.cardNumber) like concat('%', :cardNumber, '%'))
            """)
    Page<ParkingCard> search(@Param("vehicleId") Long vehicleId,
                             @Param("registrationId") Long registrationId,
                             @Param("status") ParkingCardStatus status,
                             @Param("cardNumber") String number,
                             Pageable pageable);

    // Current locking reads after the vehicle lock: avoid stale MySQL snapshots.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ParkingCard> findAllByVehicleIdAndStatus(Long vehicleId, ParkingCardStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ParkingCard> findAllByReplacesCardId(Long replacesCardId);

    // EN: Find a card by its unique, normalized number.
    // VI: Tìm thẻ theo mã duy nhất đã được chuẩn hóa.
    Optional<ParkingCard> findByCardNumber(String cardNumber);

    // EN: Check whether a card number is already used.
    // VI: Kiểm tra mã thẻ đã được sử dụng hay chưa.
    boolean existsByCardNumber(String cardNumber);

    // EN: List all cards of a vehicle, including old cards.
    // VI: Liệt kê tất cả thẻ của xe, bao gồm các thẻ cũ.
    Page<ParkingCard> findByVehicleIdOrderByIssuedAtDescIdDesc(
            Long vehicleId,
            Pageable pageable
    );

    // EN: List cards issued under a particular registration.
    // VI: Liệt kê thẻ được cấp theo một đăng ký cụ thể.
    Page<ParkingCard> findByRegistrationId(
            Long registrationId,
            Pageable pageable
    );

    // EN: List cards by their current status.
    // VI: Liệt kê thẻ theo trạng thái hiện tại.
    Page<ParkingCard> findByStatus(
            ParkingCardStatus status,
            Pageable pageable
    );

    // EN: Check for an existing ISSUED card before issuing another.
    // VI: Kiểm tra thẻ ISSUED hiện có trước khi cấp thẻ khác.
    boolean existsByVehicleIdAndStatus(
            Long vehicleId,
            ParkingCardStatus status
    );

    // EN: Retrieve a vehicle's cards with a specified status.
    // VI: Lấy danh sách thẻ của xe theo trạng thái chỉ định.
    Page<ParkingCard> findByVehicleIdAndStatus(
            Long vehicleId,
            ParkingCardStatus status,
            Pageable pageable
    );

    /**
     * EN: Lock a card before revocation, loss reporting or disabling.
     *     Must be called inside a service transaction.
     * VI: Khóa thẻ trước khi thu hồi, báo mất hoặc vô hiệu hóa.
     *     Phải gọi trong transaction của service.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ParkingCard c where c.id = :id")
    Optional<ParkingCard> findByIdForUpdate(@Param("id") Long id);
}