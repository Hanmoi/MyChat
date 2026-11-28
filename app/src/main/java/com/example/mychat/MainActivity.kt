package com.example.mychat

import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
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

    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: ChatAdapter
    private lateinit var rvMessages: RecyclerView
    private lateinit var etMessage: EditText

    // 실시간 메시지 리스너 (onDestroy에서 해제)
    private var messagesListener: ListenerRegistration? = null
    private var roomId: String = ""
    private var currentUserId: String = ""
    private var currentUserName: String = ""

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

        currentUserId = user.uid
        currentUserName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "사용자"

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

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

        rvMessages = findViewById(R.id.rvMessages)
        etMessage = findViewById(R.id.etMessage)
        val btnSend = findViewById<MaterialButton>(R.id.btnSend)

        // RecyclerView 설정: stackFromEnd = true로 최신 메시지가 아래부터 자연스럽게 쌓이게 함
        adapter = ChatAdapter(currentUserId)
        rvMessages.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        rvMessages.adapter = adapter

        // Firestore 연결 및 실시간 메시지 구독 시작
        db = FirebaseFirestore.getInstance()
        listenForMessages()

        btnSend.setOnClickListener { sendMessage() }
    }

    /**
     * 현재 채팅방의 messages 하위 컬렉션을 시간 오름차순(ASCENDING)으로 실시간 구독합니다.
     */
    private fun listenForMessages() {
        messagesListener = db.collection("rooms")
            .document(roomId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Toast.makeText(
                        this,
                        "메시지 불러오기 실패: ${error.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addSnapshotListener
                }

                // Firestore 문서를 ChatMessage 객체로 변환
                val list = snapshots?.documents?.mapNotNull { doc ->
                    doc.toObject(ChatMessage::class.java)
                } ?: emptyList()

                adapter.updateMessages(list)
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
        val text = etMessage.text.toString().trim()
        if (text.isEmpty()) return

        val now = System.currentTimeMillis()
        val message = ChatMessage(
            senderId = currentUserId,
            sender = currentUserName,
            text = text,
            timestamp = now
        )

        // 전송 직후 입력창을 먼저 비워 반응성을 높임
        etMessage.text.clear()

        val roomRef = db.collection("rooms").document(roomId)
        roomRef.collection("messages")
            .add(message)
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
                Toast.makeText(
                    this,
                    "전송 실패: ${e.localizedMessage}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 화면 종료 시 실시간 리스너 해제
        messagesListener?.remove()
    }
}
