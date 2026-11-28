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

    private lateinit var auth: FirebaseAuth
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etNickname: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. 이미 로그인된 세션이 있다면 로그인 화면을 건너뛰고 바로 채팅방 목록으로 이동
        auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            goToRoomList()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        // 2. 상태바/내비게이션바 및 키보드(IME) 영역만큼 여백을 자동 적용
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left + 48, bars.top + 48, bars.right + 48, bars.bottom + 48)
            insets
        }

        // 3. 입력창과 버튼 참조 연결
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etNickname = findViewById(R.id.etNickname)

        findViewById<MaterialButton>(R.id.btnLogin).setOnClickListener { login() }
        findViewById<MaterialButton>(R.id.btnSignUp).setOnClickListener { signUp() }
    }

    /**
     * 기존 계정으로 이메일/비밀번호 로그인을 수행합니다.
     */
    private fun login() {
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "이메일과 비밀번호를 입력해주세요.", Toast.LENGTH_SHORT).show()
            return
        }

        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { goToRoomList() }
            .addOnFailureListener { e ->
                Toast.makeText(this, "로그인 실패: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * 새 계정을 생성하고, 입력한 닉네임을 Firebase 사용자 프로필(displayName)에 저장합니다.
     */
    private fun signUp() {
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()
        val inputNickname = etNickname.text?.toString()?.trim().orEmpty()

        // Firebase Auth 기본 정책상 비밀번호는 6자 이상이어야 함
        if (email.isEmpty() || password.length < 6) {
            Toast.makeText(this, "이메일과 6자 이상의 비밀번호를 입력해주세요.", Toast.LENGTH_SHORT).show()
            return
        }

        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                // 닉네임이 비어있으면 이메일 '@' 앞부분을 기본 닉네임으로 사용
                val displayName = inputNickname.ifEmpty { email.substringBefore("@") }
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName)
                    .build()

                // 프로필 업데이트가 끝난 뒤 채팅방 목록으로 이동
                result.user?.updateProfile(profileUpdates)
                    ?.addOnCompleteListener { goToRoomList() }
                    ?: goToRoomList()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "회원가입 실패: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * 채팅방 목록 화면으로 이동하고, 현재 로그인 화면은 종료(finish)합니다.
     */
    private fun goToRoomList() {
        startActivity(Intent(this, RoomListActivity::class.java))
        finish()
    }
}
