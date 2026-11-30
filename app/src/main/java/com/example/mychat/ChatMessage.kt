package com.example.mychat

/**
 * 채팅 메시지 하나를 표현하는 데이터 클래스입니다.
 * Firestore의 toObject(ChatMessage::class.java) 변환을 위해 모든 필드에 기본값이 필요합니다.
 */
data class ChatMessage(
    val id: String = "",       // [실습 2] Firestore 메시지 문서 고유 ID (메시지 삭제 시 사용)
    val senderId: String = "", // 보낸 사람의 Firebase Auth UID (내 메시지 여부 판별용)
    val sender: String = "",   // 보낸 사람의 닉네임 (상대방 말풍선 위에 표시)
    val text: String = "",     // 메시지 본문 내용
    val timestamp: Long = 0L   // 전송 시각 (밀리초, 시간순 정렬 및 HH:mm 표시용)
)
