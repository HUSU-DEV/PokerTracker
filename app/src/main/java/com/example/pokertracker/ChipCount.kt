package com.example.pokertracker

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chip_counts")
data class ChipCount(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: String,
    val timestamp: Long = System.currentTimeMillis(),
    val rawText: String // Store original text for debugging
)
