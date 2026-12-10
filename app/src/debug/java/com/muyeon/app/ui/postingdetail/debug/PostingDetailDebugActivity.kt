package com.muyeon.app.ui.postingdetail.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.muyeon.app.ui.main.MainActivity

/**
 * ★ 2026-12-10 디버그 빌드 전용 — 가짜 서버를 끼우고 진짜 앱 화면(MainActivity)에서 공고 목록·상세를 연다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.postingdetail.debug.PostingDetailDebugActivity
 *     --es path /jobs/63     /jobs · /subs · /casting(목록 탭) | /jobs/:id · /subs/:id · /casting/:id(상세). 번호 404 = 없는 공고
 *     --ez live true         조회만 운영 서버에 그대로(쓰기는 항상 막는다) — 웹과 견줄 때
 *     --ez login true        로그인한 것으로   --ez owner true  내가 올린 공고로
 *     --ez offline true      연결 실패        --ei resumes 0    이력서 개수(기본 1)
 *     --es patch '{"status":"CLOSED"}'         상세 응답에 덧씌울 JSON
 *
 *   요청 기록: adb logcat -s PostingDetailStub   · 앱을 완전히 끄면 평소 앱으로 돌아온다.
 */
class PostingDetailDebugActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PostingDetailStub.install()
        PostingDetailStub.reset(
            PostingDetailStub.Config(
                live = intent.getBooleanExtra("live", false), loggedIn = intent.getBooleanExtra("login", false),
                owner = intent.getBooleanExtra("owner", false), offline = intent.getBooleanExtra("offline", false),
                patch = intent.getStringExtra("patch") ?: "{}", resumes = intent.getIntExtra("resumes", 1),
                applyError = intent.getStringExtra("applyError"),
            ),
        )
        MainActivity.openPath(this, intent.getStringExtra("path") ?: "/jobs")
        finish()
    }
}
