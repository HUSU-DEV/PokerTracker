package com.example.pokertracker

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hand_history")
data class HandRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val myCards: String? = null,
    val communityCards: String? = null,
    val myBalance: String? = null,
    val action: String? = null, // FOLD, CALL, RAISE, CHECK
    val street: String? = null, // PREFLOP, FLOP, TURN, RIVER
    val potSize: String? = null,
    val opponentCards: String? = null,
    val winStatus: String? = null, // "WIN", "LOSS", null
    val rawText: String? = null
)
