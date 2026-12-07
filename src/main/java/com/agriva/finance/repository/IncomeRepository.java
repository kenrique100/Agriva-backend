package com.agriva.finance.repository;

import com.agriva.finance.model.entity.Income;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IncomeRepository extends JpaRepository<Income, UUID> {

    @Query("SELECT i FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL")
    Page<Income> findByFarmIdLive(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("""
        SELECT i FROM Income i
        WHERE i.farmId = :farmId
          AND i.deletedAt IS NULL
          AND (:cursorDate IS NULL
               OR i.incomeDate < :cursorDate
               OR (i.incomeDate = :cursorDate AND i.id < :cursorId))
        ORDER BY i.incomeDate DESC, i.id DESC
    """)
    List<Income> findCursorPage(
            @Param("farmId") UUID farmId,
            @Param("cursorDate") LocalDate cursorDate,
            @Param("cursorId") UUID cursorId,
            Pageable limit);

    @Query("SELECT i FROM Income i WHERE i.id = :id AND i.farmId = :farmId AND i.deletedAt IS NULL")
    Optional<Income> findByIdAndFarmIdLive(@Param("id") UUID id, @Param("farmId") UUID farmId);

    @Query("SELECT i FROM Income i WHERE i.transactionId = :txId AND i.deletedAt IS NULL")
    List<Income> findByTransactionIdLive(@Param("txId") UUID txId);

    @Query("SELECT i FROM Income i WHERE i.transactionId IN :ids AND i.deletedAt IS NULL")
    List<Income> findByTransactionIdInLive(@Param("ids") Collection<UUID> ids);

    @Query("SELECT i FROM Income i WHERE i.farmId = :farmId " +
            "AND i.transactionId IS NULL AND i.deletedAt IS NULL")
    List<Income> findByFarmIdAndTransactionIdIsNull(@Param("farmId") UUID farmId);


    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN TRUE ELSE FALSE END FROM Income i " +
            "WHERE i.farmId = :farmId AND i.amountReceived = :amountReceived " +
            "AND i.incomeDate = :incomeDate AND i.reason = :reason AND i.deletedAt IS NULL")
    boolean existsByFarmIdAndAmountReceivedAndIncomeDateAndReasonLive(
            @Param("farmId") UUID farmId,
            @Param("amountReceived") BigDecimal amountReceived,
            @Param("incomeDate") LocalDate incomeDate,
            @Param("reason") String reason);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN TRUE ELSE FALSE END FROM Income i " +
            "WHERE i.farmId = :farmId AND i.receipt = :receipt AND i.deletedAt IS NULL")
    boolean existsByFarmIdAndReceipt(@Param("farmId") UUID farmId,
                                     @Param("receipt") String receipt);

    long countByFarmId(UUID farmId);
    long countByFarmIdAndCreatedByUserId(UUID farmId, UUID userId);

    @Query("SELECT SUM(i.amountReceived) FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL")
    BigDecimal sumAmountByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(i.amountReceived), 0) FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL")
    BigDecimal sumAmountReceivedByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(i.expectedAmount), 0) FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL")
    BigDecimal sumExpectedAmountByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(i.dueBalance), 0) FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL")
    BigDecimal sumDueBalanceByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT i.currency, SUM(i.amountReceived) FROM Income i " +
            "WHERE i.farmId = :farmId AND i.deletedAt IS NULL GROUP BY i.currency")
    List<Object[]> sumAmountGroupedByCurrency(@Param("farmId") UUID farmId);

    @Query("SELECT i.currency, SUM(i.amountReceived) FROM Income i " +
            "WHERE i.farmId = :farmId AND i.createdByUserId = :userId AND i.deletedAt IS NULL " +
            "GROUP BY i.currency")
    List<Object[]> sumAmountGroupedByCurrencyAndCreatedByUserId(
            @Param("farmId") UUID farmId, @Param("userId") UUID userId);

    @Query("SELECT i.createdByUserId, COUNT(i) FROM Income i " +
            "WHERE i.farmId = :farmId AND i.deletedAt IS NULL AND i.createdByUserId IS NOT NULL " +
            "GROUP BY i.createdByUserId")
    List<Object[]> countByFarmIdGroupedByCreator(@Param("farmId") UUID farmId);

    @Query("SELECT i.createdByUserId, SUM(i.amountReceived) FROM Income i " +
            "WHERE i.farmId = :farmId AND i.deletedAt IS NULL AND i.createdByUserId IS NOT NULL " +
            "GROUP BY i.createdByUserId")
    List<Object[]> sumGroupedByCreator(@Param("farmId") UUID farmId);

    default BigDecimal sumAmountByFarmIdOrZero(UUID farmId) {
        BigDecimal v = sumAmountByFarmId(farmId);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Query("SELECT COALESCE(SUM(i.amountReceived), 0) FROM Income i " +
            "WHERE i.farmId = :farmId AND i.pondId = :pondId " +
            "AND i.deletedAt IS NULL AND i.incomeDate BETWEEN :from AND :to")
    BigDecimal sumAmountReceivedByFarmAndPondInRange(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("SELECT COUNT(i) FROM Income i " +
            "WHERE i.farmId = :farmId AND i.pondId = :pondId " +
            "AND i.deletedAt IS NULL AND i.incomeDate BETWEEN :from AND :to")
    long countByFarmAndPondInRange(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("SELECT i.currency FROM Income i " +
            "WHERE i.farmId = :farmId AND i.pondId = :pondId AND i.deletedAt IS NULL " +
            "ORDER BY i.createdAt DESC")
    List<Currency> findCurrenciesForFarmAndPond(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            Pageable pageable);

    default Optional<String> findFirstCurrencyForFarmAndPond(UUID farmId, UUID pondId) {
        return findCurrenciesForFarmAndPond(farmId, pondId, PageRequest.of(0, 1))
                .stream().findFirst().map(Enum::name);
    }

    @Query("SELECT i.receipt FROM Income i " +
            "WHERE i.farmId = :farmId AND i.receipt IS NOT NULL")
    List<String> findReceiptsByFarmId(@Param("farmId") UUID farmId);

    @Modifying
    @Query("UPDATE Income i SET i.deletedAt = :now " +
            "WHERE i.farmId = :farmId AND i.deletedAt IS NULL")
    int softDeleteByFarmId(@Param("farmId") UUID farmId,
                           @Param("now") LocalDateTime now);

    @Query("SELECT i FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL " +
            "AND (:pondId IS NULL OR i.pondId = :pondId) " +
            "AND (:sourceType IS NULL OR i.sourceType = :sourceType)")
    Page<Income> findFilteredLive(@Param("farmId") UUID farmId,
                                  @Param("pondId") UUID pondId,
                                  @Param("sourceType") String sourceType,
                                  Pageable pageable);

    @Query("SELECT i FROM Income i WHERE i.farmId = :farmId AND i.deletedAt IS NULL " +
            "AND (:pondId IS NULL OR i.pondId = :pondId) " +
            "AND (:sourceType IS NULL OR i.sourceType = :sourceType) " +
            "AND (i.incomeDate < :cursorDate OR (i.incomeDate = :cursorDate AND i.id < :cursorId)) " +
            "ORDER BY i.incomeDate DESC, i.id DESC")
    List<Income> findFilteredCursor(@Param("farmId") UUID farmId,
                                    @Param("pondId") UUID pondId,
                                    @Param("sourceType") String sourceType,
                                    @Param("cursorDate") LocalDate cursorDate,
                                    @Param("cursorId") UUID cursorId,
                                    Pageable limit);

    Optional<Income> findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(UUID farmId, String sourceType, UUID sourceId);

    Optional<Income> findBySourceId(UUID sourceId);
    Optional<Income> findBySourceTypeAndSourceId(String sourceType, UUID sourceId);
}