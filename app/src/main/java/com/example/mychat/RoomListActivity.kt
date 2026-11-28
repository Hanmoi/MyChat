package com.example.mychat

import android.content.Intent
import android.os.Bundle
import android.view.View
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
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * 로그인 후 표시되는 채팅방 목록 화면입니다.
 * Firestore의 rooms 컬렉션을 실시간 구독하여 방 목록을 보여주고, 새 방 생성 및 로그아웃을 지원합니다.
 */
class RoomListActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: RoomAdapter
    private lateinit var tvEmpty: TextView

    // 실시간 리스너를 화면 종료 시 해제하기 위해 보관
    private var roomsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 로그인 상태가 아니면 로그인 화면으로 되돌림
        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        if (currentUser == null) {
            goToLogin()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_room_list)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 상단 바에 현재 사용자 닉네임 표시 (없으면 이메일 앞부분 사용)
        val displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@")
            ?: "사용자"
        findViewById<TextView>(R.id.tvUser).text = displayName

        // 로그아웃 버튼 클릭 시 Firebase 세션 종료 후 로그인 화면으로 이동
        findViewById<TextView>(R.id.btnLogout).setOnClickListener {
            auth.signOut()
            goToLogin()
        }

        tvEmpty = findViewById(R.id.tvEmpty)
        val rvRooms = findViewById<RecyclerView>(R.id.rvRooms)

        // 채팅방 클릭 시 해당 방의 ID와 이름을 Intent에 담아 MainActivity(채팅 화면)로 전달
        adapter = RoomAdapter { room ->
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_ROOM_ID, room.id)
                putExtra(MainActivity.EXTRA_ROOM_NAME, room.name)
            }
            startActivity(intent)
        }
        rvRooms.layoutManager = LinearLayoutManager(this)
        rvRooms.adapter = adapter

        // 오른쪽 아래 '+' 버튼 클릭 시 새 채팅방 생성 다이얼로그 표시
        findViewById<FloatingActionButton>(R.id.fabCreateRoom).setOnClickListener {
            showCreateRoomDialog()
        }

        // Firestore 인스턴스 초기화 및 실시간 방 목록 구독 시작
        db = FirebaseFirestore.getInstance()
        listenForRooms()
    }

    /**
     * Firestore의 rooms 컬렉션을 최근 메시지 시간(lastTimestamp) 내림차순으로 실시간 구독합니다.
     */
    private fun listenForRooms() {
        roomsListener = db.collection("rooms")
            .orderBy("lastTimestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Toast.makeText(
                        this,
                        "채팅방 불러오기 실패: ${error.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addSnapshotListener
                }

                // Firestore 문서들을 ChatRoom 객체 리스트로 변환
                val rooms = snapshots?.documents?.map { doc ->
                    ChatRoom(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        lastMessage = doc.getString("lastMessage").orEmpty(),
                        lastTimestamp = doc.getLong("lastTimestamp") ?: 0L
                    )
                } ?: emptyList()

                adapter.updateRooms(rooms)
                // 방이 하나도 없을 때만 안내 문구 표시
                tvEmpty.visibility = if (rooms.isEmpty()) View.VISIBLE else View.GONE
            }
    }

    /**
     * 새 채팅방 이름을 입력받는 AlertDialog를 띄웁니다.
     */
    private fun showCreateRoomDialog() {
        val input = EditText(this).apply {
            hint = "채팅방 이름 입력"
        }

        AlertDialog.Builder(this)
            .setTitle("새 채팅방 만들기")
            .setView(input)
            .setPositiveButton("만들기") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this, "채팅방 이름을 입력해주세요.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                createRoom(name)
            }
            .setNegativeButton("취소", null)
            .show()
    }

    /**
     * Firestore의 rooms 컬렉션에 새 채팅방 문서를 추가하고, 생성된 방으로 바로 입장합니다.
     */
    private fun createRoom(name: String) {
        val roomData = hashMapOf(
            "name" to name,
            "lastMessage" to "",
            "lastTimestamp" to System.currentTimeMillis()
        )

        db.collection("rooms")
            .add(roomData)
            .addOnSuccessListener { docRef ->
                // 생성된 문서 ID(docRef.id)를 넘겨서 바로 채팅방 입장
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_ROOM_ID, docRef.id)
                    putExtra(MainActivity.EXTRA_ROOM_NAME, name)
                }
                startActivity(intent)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "채팅방 생성 실패: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        // 메모리 누수 방지를 위해 화면 종료 시 Firestore 리스너 해제
        roomsListener?.remove()
    }
}
