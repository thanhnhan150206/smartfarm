package com.example.smartfarmapp2

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(
    private val messages: List<ChatMessage>
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    class ChatViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtUserMessage: TextView = view.findViewById(R.id.txtUserMessage)
        val txtBotMessage: TextView = view.findViewById(R.id.txtBotMessage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_chat_message, parent, false)

        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val item = messages[position]

        if (item.isUser) {
            holder.txtUserMessage.visibility = View.VISIBLE
            holder.txtBotMessage.visibility = View.GONE
            holder.txtUserMessage.text = item.message
        } else {
            holder.txtUserMessage.visibility = View.GONE
            holder.txtBotMessage.visibility = View.VISIBLE
            holder.txtBotMessage.text = item.message
        }
    }

    override fun getItemCount(): Int {
        return messages.size
    }
}