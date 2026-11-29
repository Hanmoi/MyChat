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
 * 채팅방 목록(RecyclerView)을 화면에 그려주는 어댑터입니다.
 * @param onRoomClick 사용자가 특정 채팅방 항목을 클릭했을 때 실행할 콜백 함수
 */
class RoomAdapter(
    private val onRoomClick: (ChatRoom) -> Unit
) : RecyclerView.Adapter<RoomAdapter.RoomViewHolder>() {

    // 화면에 표시할 채팅방 리스트
    private val rooms = mutableListOf<ChatRoom>()

    // 밀리초 타임스탬프를 "14:30" 형태로 변환하는 포맷터
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    /**
     * Firestore에서 새 방 목록을 받아올 때마다 리스트를 교체하고 화면을 갱신합니다.
     */
    fun updateRooms(newRooms: List<ChatRoom>) {
        rooms.clear()            // 기존 채팅방 목록 비우기
        rooms.addAll(newRooms)   // 새로 받아온 채팅방 목록 추가
        notifyDataSetChanged()   // RecyclerView 화면 갱신
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoomViewHolder {
        // item_room.xml 레이아웃을 실제 View 객체로 생성
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_room, parent, false)
        // 생성한 View를 감싸는 ViewHolder 반환
        return RoomViewHolder(view)
    }

    override fun onBindViewHolder(holder: RoomViewHolder, position: Int) {
        // 현재 위치(position)의 채팅방 데이터 꺼내기
        val room = rooms[position]

        // 방 이름, 마지막 메시지(없으면 안내 문구), 마지막 시간 표시
        holder.tvRoomName.text = room.name
        holder.tvLastMessage.text = room.lastMessage.ifEmpty { "아직 메시지가 없습니다." }
        holder.tvLastTime.text = if (room.lastTimestamp > 0L) {
            timeFormat.format(Date(room.lastTimestamp)) // 밀리초를 "HH:mm"으로 변환
        } else {
            "" // 시간 정보가 없으면 빈칸
        }

        // 채팅방 항목 클릭 시 RoomListActivity로 선택된 방 전달
        holder.itemView.setOnClickListener { onRoomClick(room) }
    }

    // 전체 채팅방 개수 반환
    override fun getItemCount(): Int = rooms.size

    /**
     * item_room.xml 내부의 뷰들을 보관하는 ViewHolder
     */
    class RoomViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvRoomName: TextView = view.findViewById(R.id.tvRoomName)       // 채팅방 이름 TextView
        val tvLastMessage: TextView = view.findViewById(R.id.tvLastMessage) // 마지막 메시지 미리보기 TextView
        val tvLastTime: TextView = view.findViewById(R.id.tvLastTime)       // 마지막 메시지 시간 TextView
    }
}
