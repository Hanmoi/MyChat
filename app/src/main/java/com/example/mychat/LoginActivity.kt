package com.example.mychat

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest

/**
 * 앱 실행 시 가장 먼저 열리는 로그인/회원가입 화면입니다.
 * Firebase Authentication의 이메일/비밀번호 인증을 사용합니다.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth            // Firebase 인증 인스턴스
    private lateinit var etEmail: TextInputEditText    // 이메일 입력창
    private lateinit var etPassword: TextInputEditText // 비밀번호 입력창
    private lateinit var etNickname: TextInputEditText // 닉네임 입력창 (회원가입 시 사용)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. 이미 로그인된 세션이 있다면 로그인 화면을 건너뛰고 바로 채팅방 목록으로 이동
        auth = FirebaseAuth.getInstance() // FirebaseAuth 싱글톤 인스턴스 가져오기
        if (auth.currentUser != null) {   // 현재 로그인된 사용자가 존재하면
            goToRoomList()                // 채팅방 목록 화면으로 이동
            return                        // 아래 UI 초기화 코드 실행 중단
        }

        enableEdgeToEdge()                     // 상태바/내비게이션바까지 화면을 확장(Edge-to-Edge)
        setContentView(R.layout.activity_login) // activity_login.xml 레이아웃 적용

        // 2. 상태바/내비게이션바 및 키보드(IME) 영역만큼 여백을 자동 적용
        //시스템 영역(상단 상태바, 하단 내비게이션바)이나
        // 가상 키보드가 앱 화면의 버튼·텍스트를 가리지 않도록 자동으로 여백(Padding)을 계산해 주는 리스너
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            // 시스템 바/키보드 높이에 기본 여백(48px)을 더해 패딩 설정
            v.setPadding(bars.left + 48, bars.top + 48, bars.right + 48, bars.bottom + 48)
            insets
        }

        // 3. 입력창과 버튼 참조 연결
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etNickname = findViewById(R.id.etNickname)

        // 로그인 버튼 클릭 시 login() 호출
        //구글의 디자인 시스템(Material Design) 가이드라인을 따르도록 만들어진 확장된 버튼 컴포넌트
        findViewById<MaterialButton>(R.id.btnLogin).setOnClickListener { login() }
        // 회원가입 버튼 클릭 시 signUp() 호출
        findViewById<MaterialButton>(R.id.btnSignUp).setOnClickListener { signUp() }
    }

    /**
     * 기존 계정으로 이메일/비밀번호 로그인을 수행합니다.
     */
    private fun login() {
        // 입력값에서 앞뒤 공백을 제거하고 null이면 빈 문자열로 처리
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()

        // 이메일 또는 비밀번호가 비어있으면 안내 메시지 출력 후 중단
        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "이메일과 비밀번호를 입력해주세요.", Toast.LENGTH_SHORT).show()
            return
        }

        // Firebase Auth에 이메일/비밀번호 로그인 요청
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { goToRoomList() } // 성공 시 채팅방 목록으로 이동
            .addOnFailureListener { e ->
                // 실패 시 에러 메시지를 토스트로 표시
                Toast.makeText(this, "로그인 실패: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * 새 계정을 생성하고, 입력한 닉네임을 Firebase 사용자 프로필(displayName)에 저장합니다.
     */
    private fun signUp() {
        // 입력된 이메일, 비밀번호, 닉네임 읽기 및 공백 제거
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()
        val inputNickname = etNickname.text?.toString()?.trim().orEmpty()

        // Firebase Auth 기본 정책상 비밀번호는 6자 이상이어야 함
        if (email.isEmpty() || password.length < 6) {
            Toast.makeText(this, "이메일과 6자 이상의 비밀번호를 입력해주세요.", Toast.LENGTH_SHORT).show()
            return
        }

        // Firebase Auth에 신규 계정 생성 요청
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                // 닉네임이 비어있으면 이메일 '@' 앞부분을 기본 닉네임으로 사용
                val displayName = inputNickname.ifEmpty { email.substringBefore("@") }
                // Firebase 사용자 프로필 변경 요청 객체 생성
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName)
                    .build()

                // 프로필 업데이트가 끝난 뒤 채팅방 목록으로 이동 (user가 null이면 바로 이동)
                result.user?.updateProfile(profileUpdates)
                    ?.addOnCompleteListener { goToRoomList() }
                    ?: goToRoomList()
            }
            .addOnFailureListener { e ->
                // 회원가입 실패 시 에러 메시지 표시
                Toast.makeText(this, "회원가입 실패: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * 채팅방 목록 화면으로 이동하고, 현재 로그인 화면은 종료(finish)합니다.
     */
    private fun goToRoomList() {
        startActivity(Intent(this, RoomListActivity::class.java)) // RoomListActivity 실행
        finish() // 뒤로가기 시 로그인 화면으로 돌아오지 않도록 현재 Activity 종료
    }
}
