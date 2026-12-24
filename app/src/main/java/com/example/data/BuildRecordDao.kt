package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BuildRecordDao {
  @Query("SELECT * FROM build_records ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<BuildRecordEntity>>

  @Query("SELECT * FROM build_records WHERE id = :id LIMIT 1")
  fun observeById(id: Long): Flow<BuildRecordEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(record: BuildRecordEntity): Long

  @Query("DELETE FROM build_records WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("SELECT COALESCE(SUM(outputSizeBytes), 0) FROM build_records")
  fun observeTotalSizeBytes(): Flow<Long>
}
