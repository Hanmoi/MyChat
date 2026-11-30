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
 * @param onMessageLongClick 말풍선을 길게 눌렀을 때 실행할 콜백 함수 (메시지 삭제 등)
 */
class ChatAdapter(
    private val currentUserId: String,
    private val onMessageLongClick: (ChatMessage) -> Unit // [실습 2] 말풍선 길게 누르기 콜백
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        // 말풍선 레이아웃을 구분하기 위한 뷰 타입 상수
        private const val VIEW_TYPE_MINE = 1
        private const val VIEW_TYPE_OTHER = 2
    }

    // 화면에 표시할 메시지 리스트 (내부에서만 수정 가능)
    private val messages = mutableListOf<ChatMessage>()
    // 밀리초 타임스탬프를 "HH:mm"(예: 14:30) 형식 문자열로 변환하는 포맷터
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    /**
     * Firestore에서 실시간으로 전달받은 메시지 목록으로 갱신합니다.
     */
    fun updateMessages(newMessages: List<ChatMessage>) {
        messages.clear()              // 기존 목록 비우기
        messages.addAll(newMessages)  // 새로 받은 메시지 목록 채우기
        notifyDataSetChanged()        // RecyclerView 전체 항목 다시 그리기 요청
    }

    /**
     * 메시지의 작성자 UID와 현재 로그인 UID를 비교해 뷰 타입을 결정합니다.
     */
    override fun getItemViewType(position: Int): Int {
        // 보낸 사람 UID가 내 UID와 같으면 VIEW_TYPE_MINE, 다르면 VIEW_TYPE_OTHER 반환
        return if (messages[position].senderId == currentUserId) VIEW_TYPE_MINE else VIEW_TYPE_OTHER
    }

    /**
     * 뷰 타입에 따라 내 말풍선(오른쪽) 또는 상대방 말풍선(왼쪽) 레이아웃을 생성합니다.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        // XML 레이아웃을 View 객체로 변환할 LayoutInflater 획득
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_MINE) {
            // 내 메시지용 레이아웃(item_message_mine.xml) 생성
            val view = inflater.inflate(R.layout.item_message_mine, parent, false)
            MineViewHolder(view)
        } else {
            // 상대방 메시지용 레이아웃(item_message_other.xml) 생성
            val view = inflater.inflate(R.layout.item_message_other, parent, false)
            OtherViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        // 현재 위치(position)에 해당하는 메시지 데이터 가져오기
        val message = messages[position]
        // timestamp가 유효(> 0)하면 "HH:mm" 문자열로 변환, 아니면 빈 문자열
        val formattedTime = if (message.timestamp > 0L) {
            timeFormat.format(Date(message.timestamp))
        } else {
            ""
        }

        // ViewHolder 타입에 맞게 텍스트와 시간 바인딩
        when (holder) {
            is MineViewHolder -> {
                holder.tvMessage.text = message.text  // 내 메시지 내용 설정
                holder.tvTime.text = formattedTime    // 전송 시간 설정
            }
            is OtherViewHolder -> {
                holder.tvSender.text = message.sender // 상대방 닉네임 설정
                holder.tvMessage.text = message.text  // 상대방 메시지 내용 설정
                holder.tvTime.text = formattedTime    // 전송 시간 설정
            }
        }

        // [실습 2] 말풍선 길게 누르기(LongClick) 이벤트 연결
        holder.itemView.setOnLongClickListener {
            onMessageLongClick(message)
            true
        }
    }

    // RecyclerView에 표시할 전체 메시지 개수 반환
    override fun getItemCount(): Int = messages.size

    /** 내 말풍선(item_message_mine.xml)용 ViewHolder */
    class MineViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage) // 메시지 본문 TextView
        val tvTime: TextView = view.findViewById(R.id.tvTime)       // 전송 시간 TextView
    }

    /** 상대방 말풍선(item_message_other.xml)용 ViewHolder */
    class OtherViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvSender: TextView = view.findViewById(R.id.tvSender)   // 보낸 사람 닉네임 TextView
        val tvMessage: TextView = view.findViewById(R.id.tvMessage) // 메시지 본문 TextView
        val tvTime: TextView = view.findViewById(R.id.tvTime)       // 전송 시간 TextView
    }
}
