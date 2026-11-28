package com.example.mychat

/**
 * 채팅방 하나를 표현하는 데이터 클래스입니다.
 * Firestore의 rooms/{roomId} 문서 구조와 매칭됩니다.
 */
data class ChatRoom(
    val id: String = "",          // Firestore 문서 고유 ID (채팅방 식별자)
    val name: String = "",        // 채팅방 이름
    val lastMessage: String = "", // 가장 최근에 전송된 메시지 내용 (목록 미리보기용)
    val lastTimestamp: Long = 0L  // 가장 최근 메시지 전송 시각 (밀리초, 최신순 정렬에 사용)
)
