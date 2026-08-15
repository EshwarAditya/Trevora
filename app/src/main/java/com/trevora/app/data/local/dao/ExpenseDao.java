package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.ExpenseEntity;

import java.util.List;

/**
 * Room Data Access Object operating on `trip_expenses` table.
 */
@Dao
public interface ExpenseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(ExpenseEntity expense);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<ExpenseEntity> expenses);

    @Update
    void update(ExpenseEntity expense);

    @Query("SELECT SUM(amount) FROM trip_expenses WHERE userId = :userId")
    Double getTotalExpenseAmountForUser(String userId);

    @Query("SELECT * FROM trip_expenses WHERE tripId = :tripId ORDER BY timestampMs DESC")
    List<ExpenseEntity> getExpensesForTrip(String tripId);

    @Query("SELECT * FROM trip_expenses WHERE tripId = :tripId ORDER BY timestampMs DESC")
    LiveData<List<ExpenseEntity>> getExpensesLiveData(String tripId);

    @Query("SELECT SUM(amount) FROM trip_expenses WHERE tripId = :tripId")
    Double getTotalExpenseForTrip(String tripId);

    @Query("SELECT SUM(amount) FROM trip_expenses WHERE tripId = :tripId")
    LiveData<Double> getTotalExpenseLiveData(String tripId);

    @Query("SELECT * FROM trip_expenses WHERE id = :id LIMIT 1")
    ExpenseEntity getById(String id);

    @Query("DELETE FROM trip_expenses WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM trip_expenses WHERE tripId = :tripId")
    void deleteByTripId(String tripId);

    @Query("UPDATE trip_expenses SET syncStatus = :syncStatus WHERE id = :id")
    void updateSyncStatus(String id, String syncStatus);

    @Query("SELECT * FROM trip_expenses WHERE syncStatus != 'SYNCED'")
    List<ExpenseEntity> getPendingSync();

    @Query("SELECT COUNT(*) FROM trip_expenses WHERE tripId = :tripId AND rawTransactionData = :rawData AND rawTransactionData != '{}'")
    int countDuplicateRawData(String tripId, String rawData);

    @Query("SELECT COUNT(*) FROM trip_expenses WHERE tripId = :tripId AND amount = :amount AND description = :description AND paymentMethod = :method")
    int countMatchingExpense(String tripId, double amount, String description, String method);
}
