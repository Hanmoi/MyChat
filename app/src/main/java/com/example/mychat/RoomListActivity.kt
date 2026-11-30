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
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * 로그인 후 표시되는 채팅방 목록 화면입니다.
 * Firestore의 rooms 컬렉션을 실시간 구독하여 방 목록을 보여주고, 새 방 생성 및 로그아웃을 지원합니다.
 */
class RoomListActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth      // Firebase 인증 인스턴스
    private lateinit var db: FirebaseFirestore   // Firestore 데이터베이스 인스턴스
    private lateinit var adapter: RoomAdapter    // 채팅방 목록 RecyclerView 어댑터
    private lateinit var tvEmpty: TextView       // 채팅방이 없을 때 표시할 안내 문구 TextView

    // 실시간 리스너를 화면 종료 시 해제하기 위해 보관
    private var roomsListener: ListenerRegistration? = null
    // [실습 3] Firestore에서 받아온 전체 채팅방 원본 목록 (검색 필터링용)
    private var allRooms: List<ChatRoom> = emptyList()
    // [실습 3] 현재 입력된 채팅방 검색 키워드
    private var searchKeyword: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 로그인 상태가 아니면 로그인 화면으로 되돌림
        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        if (currentUser == null) {
            goToLogin()
            return
        }

        enableEdgeToEdge()                         // Edge-to-Edge 전체 화면 레이아웃 활성화
        setContentView(R.layout.activity_room_list) // activity_room_list.xml 레이아웃 적용

        // 상태바/내비게이션바 영역만큼 루트 뷰 패딩 설정
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 상단 바에 현재 사용자 닉네임 표시 (없으면 이메일 앞부분, 그것도 없으면 "사용자")
        //takeIf(참이면 사용자이름, 거짓이면 Null)
        //?:엘비스연산자 앞부분이 Null이면 @앞의 아이디를 불러움, 그것도 없으면 사용자
        val displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@")
            ?: "사용자"
        val tvUser = findViewById<TextView>(R.id.tvUser)
        tvUser.text = displayName
        // [실습 1] 닉네임 클릭 시 닉네임 변경 다이얼로그 표시
        tvUser.setOnClickListener { showChangeNicknameDialog(tvUser) }

        // 로그아웃 버튼 클릭 시 Firebase 세션 종료 후 로그인 화면으로 이동
        findViewById<TextView>(R.id.btnLogout).setOnClickListener {
            auth.signOut()
            goToLogin()
        }

        // [실습 3] 채팅방 검색창 입력 변화 감지 -> 실시간 필터링 적용
        findViewById<EditText>(R.id.etSearchRoom).addTextChangedListener { editable ->
            searchKeyword = editable?.toString()?.trim().orEmpty()
            applyRoomFilter()
        }

        tvEmpty = findViewById(R.id.tvEmpty)               // 빈 목록 안내 TextView 연결
        val rvRooms = findViewById<RecyclerView>(R.id.rvRooms) // 채팅방 목록 RecyclerView 연결

        // 채팅방 클릭 시 해당 방의 ID와 이름을 Intent에 담아 MainActivity(채팅 화면)로 전달
        adapter = RoomAdapter { room ->
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_ROOM_ID, room.id)     // 선택한 방의 Firestore 문서 ID
                putExtra(MainActivity.EXTRA_ROOM_NAME, room.name) // 선택한 방의 이름
            }
            startActivity(intent) // 채팅방 화면으로 이동
        }
        rvRooms.layoutManager = LinearLayoutManager(this) // 세로 리스트 형태로 배치
        rvRooms.adapter = adapter                         // RecyclerView에 어댑터 연결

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
            //Firestore 쿼리에서 orderBy는 "데이터베이스에서 문서 목록을 가져올 때 특정 기준(필드)에 맞춰 순서를 정렬하라"는 함수
            .orderBy("lastTimestamp", Query.Direction.DESCENDING) // 최신 대화가 있는 방이 위로 오도록 정렬
            .addSnapshotListener { snapshots, error ->//데이터베이스의 특정 컬렉션이나 문서를 실시간으로 계속 감시(구독)하고 있다가,
                // 데이터가 추가·수정·삭제될 때마다 즉시 최신 데이터를 자동으로 받아오는 리스너
                // 네트워크 오류나 권한 문제 발생 시 토스트 표시 후 종료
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
                        id = doc.id,                                     // 문서 ID
                        name = doc.getString("name").orEmpty(),          // 방 이름
                        lastMessage = doc.getString("lastMessage").orEmpty(), // 마지막 메시지
                        lastTimestamp = doc.getLong("lastTimestamp") ?: 0L    // 마지막 메시지 시간
                    )
                } ?: emptyList()

                allRooms = rooms   // [실습 3] 전체 채팅방 원본 목록 갱신
                applyRoomFilter()  // [실습 3] 현재 검색어에 맞춰 필터링 후 화면 반영
            }
    }

    /**
     * [실습 3] 전체 채팅방 목록(allRooms)에서 검색 키워드(searchKeyword)가 포함된 방만 추려 어댑터에 반영합니다.
     */
    private fun applyRoomFilter() {
        val filtered = if (searchKeyword.isEmpty()) {
            allRooms
        } else {
            allRooms.filter { room ->
                room.name.contains(searchKeyword, ignoreCase = true)
            }
        }
        adapter.updateRooms(filtered)
        // 표시할 방이 하나도 없을 때만 안내 문구 표시
        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    /**
     * [실습 1] 사용자 닉네임을 변경하는 AlertDialog를 띄우고, Firebase 프로필과 상단 tvUser를 즉시 갱신합니다.
     */
    private fun showChangeNicknameDialog(tvUser: TextView) {
        val input = EditText(this).apply {
            hint = "새 닉네임 입력"
            setText(tvUser.text)
            setSelection(text.length)
        }

        AlertDialog.Builder(this)
            .setTitle("닉네임 변경")
            .setView(input)
            .setPositiveButton("변경") { _, _ ->
                val newNickname = input.text.toString().trim()
                if (newNickname.isEmpty()) {
                    Toast.makeText(this, "닉네임을 입력해주세요.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(newNickname)
                    .build()

                auth.currentUser?.updateProfile(profileUpdates)
                    ?.addOnSuccessListener {
                        tvUser.text = newNickname // 변경된 닉네임 즉시 반영
                        Toast.makeText(this, "닉네임이 변경되었습니다.", Toast.LENGTH_SHORT).show()
                    }
                    ?.addOnFailureListener { e ->
                        Toast.makeText(
                            this,
                            "닉네임 변경 실패: ${e.localizedMessage}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    /**
     * 새 채팅방 이름을 입력받는 AlertDialog를 띄웁니다.
     */
    private fun showCreateRoomDialog() {
        // 다이얼로그 안에 넣을 텍스트 입력창 생성
        val input = EditText(this).apply {
            hint = "채팅방 이름 입력"
        }

        AlertDialog.Builder(this)
            .setTitle("새 채팅방 만들기")
            .setView(input)
            .setPositiveButton("만들기") { _, _ ->
                val name = input.text.toString().trim() // 입력값 공백 제거
                if (name.isEmpty()) {                   // 빈 이름 방지
                    Toast.makeText(this, "채팅방 이름을 입력해주세요.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                createRoom(name) // Firestore에 새 채팅방 생성
            }
            .setNegativeButton("취소", null) // 취소 버튼 클릭 시 다이얼로그만 닫힘
            .show()
    }

    /**
     * Firestore의 rooms 컬렉션에 새 채팅방 문서를 추가하고, 생성된 방으로 바로 입장합니다.
     */
    private fun createRoom(name: String) {
        // Firestore에 저장할 채팅방 초기 데이터 맵
        val roomData = hashMapOf(
            "name" to name, //채팅방
            "lastMessage" to "", //빈 문자열
            "lastTimestamp" to System.currentTimeMillis() //현재 시간
        )

        db.collection("rooms")
            .add(roomData) // 자동 생성 ID로 새 문서 추가
            .addOnSuccessListener { docRef -> //방금 생성된 문서의 정보를 docRef로 전달
                // 생성된 문서 ID(docRef.id)를 넘겨서 바로 채팅방 입장
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_ROOM_ID, docRef.id)
                    putExtra(MainActivity.EXTRA_ROOM_NAME, name)
                }
                startActivity(intent)
            }
            .addOnFailureListener { e ->
                // 생성 실패 시 에러 메시지 표시
                Toast.makeText(this, "채팅방 생성 실패: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * 로그인 화면으로 이동하고 현재 화면을 종료합니다.
     */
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
