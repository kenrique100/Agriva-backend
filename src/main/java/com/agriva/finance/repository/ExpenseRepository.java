package com.agriva.finance.repository;

import com.agriva.finance.model.entity.Expense;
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
public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    @Query("SELECT e FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL")
    Page<Expense> findByFarmIdLive(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("""
        SELECT e FROM Expense e
        WHERE e.farmId = :farmId
          AND e.deletedAt IS NULL
          AND (:cursorDate IS NULL
               OR e.expenseDate < :cursorDate
               OR (e.expenseDate = :cursorDate AND e.id < :cursorId))
        ORDER BY e.expenseDate DESC, e.id DESC
    """)
    List<Expense> findCursorPage(
            @Param("farmId") UUID farmId,
            @Param("cursorDate") LocalDate cursorDate,
            @Param("cursorId") UUID cursorId,
            Pageable limit);

    @Query("SELECT e FROM Expense e WHERE e.id = :id AND e.farmId = :farmId AND e.deletedAt IS NULL")
    Optional<Expense> findByIdAndFarmIdLive(@Param("id") UUID id, @Param("farmId") UUID farmId);

    @Query("SELECT e FROM Expense e WHERE e.transactionId = :txId AND e.deletedAt IS NULL")
    List<Expense> findByTransactionIdLive(@Param("txId") UUID txId);

    @Query("SELECT e FROM Expense e WHERE e.transactionId IN :ids AND e.deletedAt IS NULL")
    List<Expense> findByTransactionIdInLive(@Param("ids") Collection<UUID> ids);

    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN TRUE ELSE FALSE END FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.amountPaid = :amountPaid " +
            "AND e.expenseDate = :expenseDate AND e.reason = :reason AND e.deletedAt IS NULL")
    boolean existsByFarmIdAndAmountPaidAndExpenseDateAndReasonLive(
            @Param("farmId") UUID farmId,
            @Param("amountPaid") BigDecimal amountPaid,
            @Param("expenseDate") LocalDate expenseDate,
            @Param("reason") String reason);

    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN TRUE ELSE FALSE END FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.receipt = :receipt AND e.deletedAt IS NULL")
    boolean existsByFarmIdAndReceipt(@Param("farmId") UUID farmId,
                                     @Param("receipt") String receipt);

    long countByFarmId(UUID farmId);
    long countByFarmIdAndCreatedByUserId(UUID farmId, UUID userId);

    @Query("SELECT SUM(e.amountPaid) FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL")
    BigDecimal sumAmountByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(e.amountPaid), 0) FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL")
    BigDecimal sumAmountPaidByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(e.expectedAmount), 0) FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL")
    BigDecimal sumExpectedAmountByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(e.dueBalance), 0) FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL")
    BigDecimal sumDueBalanceByFarmId(@Param("farmId") UUID farmId);

    @Query("SELECT e.currency, SUM(e.amountPaid) FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.deletedAt IS NULL GROUP BY e.currency")
    List<Object[]> sumAmountGroupedByCurrency(@Param("farmId") UUID farmId);

    @Query("SELECT e.currency, SUM(e.amountPaid) FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.createdByUserId = :userId AND e.deletedAt IS NULL " +
            "GROUP BY e.currency")
    List<Object[]> sumAmountGroupedByCurrencyAndCreatedByUserId(
            @Param("farmId") UUID farmId, @Param("userId") UUID userId);

    @Query("SELECT e.createdByUserId, COUNT(e) FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.deletedAt IS NULL AND e.createdByUserId IS NOT NULL " +
            "GROUP BY e.createdByUserId")
    List<Object[]> countByFarmIdGroupedByCreator(@Param("farmId") UUID farmId);

    @Query("SELECT e.createdByUserId, SUM(e.amountPaid) FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.deletedAt IS NULL AND e.createdByUserId IS NOT NULL " +
            "GROUP BY e.createdByUserId")
    List<Object[]> sumGroupedByCreator(@Param("farmId") UUID farmId);

    default BigDecimal sumAmountByFarmIdOrZero(UUID farmId) {
        BigDecimal v = sumAmountByFarmId(farmId);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Query("SELECT COALESCE(SUM(e.amountPaid), 0) FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.pondId = :pondId " +
            "AND e.deletedAt IS NULL AND e.expenseDate BETWEEN :from AND :to")
    BigDecimal sumAmountPaidByFarmAndPondInRange(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("SELECT COUNT(e) FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.pondId = :pondId " +
            "AND e.deletedAt IS NULL AND e.expenseDate BETWEEN :from AND :to")
    long countByFarmAndPondInRange(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("SELECT e.currency FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.pondId = :pondId AND e.deletedAt IS NULL " +
            "ORDER BY e.createdAt DESC")
    List<Currency> findCurrenciesForFarmAndPond(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            Pageable pageable);

    default Optional<String> findFirstCurrencyForFarmAndPond(UUID farmId, UUID pondId) {
        return findCurrenciesForFarmAndPond(farmId, pondId, PageRequest.of(0, 1))
                .stream().findFirst().map(Enum::name);
    }

    @Query("SELECT e.receipt FROM Expense e " +
            "WHERE e.farmId = :farmId AND e.receipt IS NOT NULL")
    List<String> findReceiptsByFarmId(@Param("farmId") UUID farmId);

    @Modifying
    @Query("UPDATE Expense e SET e.deletedAt = :now " +
            "WHERE e.farmId = :farmId AND e.deletedAt IS NULL")
    int softDeleteByFarmId(@Param("farmId") UUID farmId,
                           @Param("now") LocalDateTime now);

    @Query("SELECT e FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL " +
            "AND (:pondId IS NULL OR e.pondId = :pondId) " +
            "AND (:sourceType IS NULL OR e.sourceType = :sourceType)")
    Page<Expense> findFilteredLive(@Param("farmId") UUID farmId,
                                   @Param("pondId") UUID pondId,
                                   @Param("sourceType") String sourceType,
                                   Pageable pageable);

    @Query("SELECT e FROM Expense e WHERE e.farmId = :farmId AND e.deletedAt IS NULL " +
            "AND (:pondId IS NULL OR e.pondId = :pondId) " +
            "AND (:sourceType IS NULL OR e.sourceType = :sourceType) " +
            "AND (e.expenseDate < :cursorDate OR (e.expenseDate = :cursorDate AND e.id < :cursorId)) " +
            "ORDER BY e.expenseDate DESC, e.id DESC")
    List<Expense> findFilteredCursor(@Param("farmId") UUID farmId,
                                     @Param("pondId") UUID pondId,
                                     @Param("sourceType") String sourceType,
                                     @Param("cursorDate") LocalDate cursorDate,
                                     @Param("cursorId") UUID cursorId,
                                     Pageable limit);

    Optional<Expense> findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(UUID farmId, String sourceType, UUID sourceId);

    Optional<Expense> findBySourceId(UUID sourceId);
    Optional<Expense> findBySourceTypeAndSourceId(String sourceType, UUID sourceId);
}