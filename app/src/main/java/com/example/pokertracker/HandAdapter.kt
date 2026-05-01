package com.example.pokertracker

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class HandAdapter : RecyclerView.Adapter<HandAdapter.HandViewHolder>() {
    private var hands = listOf<HandRecord>()

    fun setHands(newHands: List<HandRecord>) {
        this.hands = newHands
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HandViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_hand, parent, false)
        return HandViewHolder(view)
    }

    override fun onBindViewHolder(holder: HandViewHolder, position: Int) {
        val hand = hands[position]
        
        // Use the first column (Result) to show the scan ID or Hand Status
        holder.result.text = hand.winStatus ?: hand.street ?: "---"
        holder.result.setTextColor(if (hand.winStatus == "WIN") Color.GREEN else if (hand.winStatus == "LOSS") Color.RED else Color.LTGRAY)
        
        holder.myHand.text = hand.myCards ?: ""
        holder.action.text = hand.action ?: ""
        
        // Show raw OCR text in the BOARD column for debugging
        holder.board.text = if (hand.communityCards != null) hand.communityCards else hand.rawText ?: ""
        
        holder.opponent.text = hand.opponentCards ?: ""
    }

    override fun getItemCount() = hands.size

    class HandViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val result: TextView = view.findViewById(R.id.textResult)
        val myHand: TextView = view.findViewById(R.id.textMyHand)
        val action: TextView = view.findViewById(R.id.textAction)
        val board: TextView = view.findViewById(R.id.textBoard)
        val opponent: TextView = view.findViewById(R.id.textOpponent)
    }
}
