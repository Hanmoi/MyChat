package com.example.mychat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 채팅 메시지 목록(RecyclerView)을 말풍선 형태로 그려주는 어댑터입니다.
 * @param currentUserId 현재 로그인한 사용자의 UID (내 메시지 vs 상대방 메시지 구분용)
 */
class ChatAdapter(
    private val currentUserId: String
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        // 말풍선 레이아웃을 구분하기 위한 뷰 타입 상수
        private const val VIEW_TYPE_MINE = 1
        private const val VIEW_TYPE_OTHER = 2
    }

    // 화면에 표시할 메시지 리스트
    private val messages = mutableListOf<ChatMessage>()
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    /**
     * Firestore에서 실시간으로 전달받은 메시지 목록으로 갱신합니다.
     */
    fun updateMessages(newMessages: List<ChatMessage>) {
        messages.clear()
        messages.addAll(newMessages)
        notifyDataSetChanged()
    }

    /**
     * 메시지의 작성자 UID와 현재 로그인 UID를 비교해 뷰 타입을 결정합니다.
     */
    override fun getItemViewType(position: Int): Int {
        return if (messages[position].senderId == currentUserId) VIEW_TYPE_MINE else VIEW_TYPE_OTHER
    }

    /**
     * 뷰 타입에 따라 내 말풍선(오른쪽) 또는 상대방 말풍선(왼쪽) 레이아웃을 생성합니다.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_MINE) {
            val view = inflater.inflate(R.layout.item_message_mine, parent, false)
            MineViewHolder(view)
        } else {
            val view = inflater.inflate(R.layout.item_message_other, parent, false)
            OtherViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = messages[position]
        val formattedTime = if (message.timestamp > 0L) {
            timeFormat.format(Date(message.timestamp))
        } else {
            ""
        }

        // ViewHolder 타입에 맞게 텍스트와 시간 바인딩
        when (holder) {
            is MineViewHolder -> {
                holder.tvMessage.text = message.text
                holder.tvTime.text = formattedTime
            }
            is OtherViewHolder -> {
                holder.tvSender.text = message.sender
                holder.tvMessage.text = message.text
                holder.tvTime.text = formattedTime
            }
        }
    }

    override fun getItemCount(): Int = messages.size

    /** 내 말풍선(item_message_mine.xml)용 ViewHolder */
    class MineViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
    }

    /** 상대방 말풍선(item_message_other.xml)용 ViewHolder */
    class OtherViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvSender: TextView = view.findViewById(R.id.tvSender)
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
    }
}
