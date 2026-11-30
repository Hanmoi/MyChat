package com.example.mychat

import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * 선택한 채팅방 내부의 실시간 대화 화면입니다.
 * Firestore의 rooms/{roomId}/messages 하위 컬렉션을 실시간으로 읽고 씁니다.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        // RoomListActivity에서 Intent로 전달받는 키 상수
        const val EXTRA_ROOM_ID = "extra_room_id"
        const val EXTRA_ROOM_NAME = "extra_room_name"
    }

    private lateinit var db: FirebaseFirestore   // Firestore 데이터베이스 인스턴스
    private lateinit var adapter: ChatAdapter    // 채팅 메시지 목록 어댑터
    private lateinit var rvMessages: RecyclerView // 메시지 목록 RecyclerView
    private lateinit var etMessage: EditText     // 메시지 입력창

    // 실시간 메시지 리스너 (onDestroy에서 해제)
    private var messagesListener: ListenerRegistration? = null
    private var roomId: String = ""          // 현재 입장한 채팅방의 Firestore 문서 ID
    private var currentUserId: String = ""   // 현재 로그인한 사용자의 UID
    private var currentUserName: String = "" // 현재 로그인한 사용자의 닉네임

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 현재 로그인한 사용자 정보와 전달받은 채팅방 정보 확인
        val user = FirebaseAuth.getInstance().currentUser
        roomId = intent.getStringExtra(EXTRA_ROOM_ID).orEmpty()
        val roomName = intent.getStringExtra(EXTRA_ROOM_NAME).orEmpty().ifEmpty { "채팅방" }

        // 비정상 진입(미로그인 또는 방 ID 누락) 시 화면 종료
        if (user == null || roomId.isEmpty()) {
            finish()
            return
        }

        // 현재 사용자 UID 및 표시할 닉네임 결정
        currentUserId = user.uid
        currentUserName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "사용자"

        enableEdgeToEdge()                     // Edge-to-Edge 전체 화면 레이아웃 활성화
        setContentView(R.layout.activity_main) // activity_main.xml 레이아웃 적용

        // 시스템 바 + 키보드(IME) 인셋을 함께 적용해 키보드가 올라올 때 입력창이 가려지지 않게 함
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 상단 바에 방 제목 표시 및 뒤로가기 버튼 연결
        findViewById<TextView>(R.id.tvRoomTitle).text = roomName
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        // 메시지 목록, 입력창, 전송 버튼 참조 연결
        rvMessages = findViewById(R.id.rvMessages)
        etMessage = findViewById(R.id.etMessage)
        val btnSend = findViewById<MaterialButton>(R.id.btnSend)

        // RecyclerView 설정: stackFromEnd = true로 최신 메시지가 아래부터 자연스럽게 쌓이게 함
        adapter = ChatAdapter(currentUserId) { message ->
            // [실습 2] 내가 보낸 메시지일 때만 삭제 확인 다이얼로그 표시
            if (message.senderId == currentUserId && message.id.isNotEmpty()) {
                showDeleteMessageDialog(message)
            }
        }
        rvMessages.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        rvMessages.adapter = adapter

        // Firestore 연결 및 실시간 메시지 구독 시작
        db = FirebaseFirestore.getInstance()
        listenForMessages()

        // 전송 버튼 클릭 시 sendMessage() 호출
        btnSend.setOnClickListener { sendMessage() }
    }

    /**
     * 현재 채팅방의 messages 하위 컬렉션을 시간 오름차순(ASCENDING)으로 실시간 구독합니다.
     */
    private fun listenForMessages() {
        messagesListener = db.collection("rooms")
            .document(roomId)                                 // 현재 채팅방 문서 선택
            .collection("messages")                           // 하위 messages 컬렉션 선택
            .orderBy("timestamp", Query.Direction.ASCENDING)  // 오래된 메시지 -> 최신 메시지 순 정렬
            //현재 입장한 채팅방(roomId) 내부의 messages 컬렉션을 실시간으로 감시하다가,
            // 새 채팅 메시지가 올라올 때마다 즉시 화면 목록을 갱신하고 맨 아래로 스크롤해 주는 역할
            .addSnapshotListener { snapshots, error ->
                // 오류 발생 시 토스트 표시 후 종료
                if (error != null) {
                    Toast.makeText(
                        this,
                        "메시지 불러오기 실패: ${error.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addSnapshotListener
                }

                // Firestore 문서를 ChatMessage 객체로 변환 (변환 실패한 null은 제외)
                //mapNotNull: 문서 목록을 하나씩(doc) 꺼내서 중괄호 안의 코드로 변환한 뒤 새로운 리스트로 만듭니다.
                // 이때 변환 결과가 null인 항목은 자동으로 버리고 유효한 값만 리스트에 담아주는 매우 편리한 Kotlin
                val list = snapshots?.documents?.mapNotNull { doc ->
                    // [실습 2] 메시지 문서 ID(doc.id)를 ChatMessage.id에 함께 저장
                    doc.toObject(ChatMessage::class.java)?.copy(id = doc.id)
                } ?: emptyList()

                adapter.updateMessages(list) // 어댑터에 새 메시지 목록 반영
                // 새 메시지가 도착하면 리스트의 가장 마지막 위치로 자동 스크롤
                if (list.isNotEmpty()) {
                    rvMessages.scrollToPosition(list.size - 1)
                }
            }
    }

    /**
     * 입력창의 텍스트를 Firestore에 저장하고, 채팅방 목록용 요약 정보(lastMessage, lastTimestamp)도 함께 갱신합니다.
     */
    private fun sendMessage() {
        val text = etMessage.text.toString().trim() // 입력 텍스트 앞뒤 공백 제거
        if (text.isEmpty()) return                  // 빈 메시지는 전송하지 않음

        val now = System.currentTimeMillis()        // 현재 시각(밀리초)
        // Firestore에 저장할 ChatMessage 객체 생성
        val message = ChatMessage(
            senderId = currentUserId,
            sender = currentUserName,
            text = text,
            timestamp = now
        )

        // 전송 직후 입력창을 먼저 비워 반응성을 높임
        etMessage.text.clear()

        // 현재 채팅방 문서 참조 획득
        val roomRef = db.collection("rooms").document(roomId)
        roomRef.collection("messages")
            .add(message) // messages 하위 컬렉션에 새 메시지 문서 추가
            .addOnSuccessListener {
                // 메시지 저장 성공 시 채팅방 문서의 마지막 메시지/시간 업데이트
                roomRef.update(
                    mapOf(
                        "lastMessage" to text,
                        "lastTimestamp" to now
                    )
                )
            }
            .addOnFailureListener { e ->
                // 전송 실패 시 에러 메시지 표시
                Toast.makeText(
                    this,
                    "전송 실패: ${e.localizedMessage}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    /**
     * [실습 2] 내가 보낸 메시지를 삭제할지 확인하는 AlertDialog를 띄웁니다.
     */
    private fun showDeleteMessageDialog(message: ChatMessage) {
        AlertDialog.Builder(this)
            .setTitle("메시지 삭제")
            .setMessage("이 메시지를 삭제하시겠습니까?")
            .setPositiveButton("삭제") { _, _ ->
                // Firestore에서 rooms/{roomId}/messages/{msgId} 문서 삭제
                db.collection("rooms")
                    .document(roomId)
                    .collection("messages")
                    .document(message.id)
                    .delete()
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            this,
                            "삭제 실패: ${e.localizedMessage}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        // 화면 종료 시 실시간 리스너 해제
        messagesListener?.remove()
    }
}
