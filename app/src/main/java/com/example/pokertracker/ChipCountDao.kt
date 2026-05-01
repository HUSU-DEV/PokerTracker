package com.example.pokertracker

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ChipCountDao {
    @Insert
    suspend fun insert(chipCount: ChipCount)

    @Insert
    suspend fun insertHand(hand: HandRecord)

    @Query("SELECT * FROM hand_history ORDER BY timestamp DESC")
    suspend fun getAllHands(): List<HandRecord>

    @Query("SELECT * FROM chip_counts ORDER BY timestamp DESC")
    suspend fun getAll(): List<ChipCount>

    @Query("DELETE FROM hand_history")
    suspend fun deleteAllHands()
}
