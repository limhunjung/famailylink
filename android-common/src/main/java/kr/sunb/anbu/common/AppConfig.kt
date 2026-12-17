package kr.sunb.anbu.common

import android.app.Activity
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kr.sunb.anbu.core.StatusBackend
import kr.sunb.anbu.core.SupabaseStatusBackend
import kr.sunb.anbu.core.UpdateChecker

/** 각 앱의 Application 에서 한 번 init 합니다. 값은 빌드할 때 BuildConfig 로 들어옵니다. */
object AppConfig {
    lateinit var versionName: String; private set
    lateinit var launcherActivity: Class<out Activity>; private set
    private lateinit var supabaseUrl: String
    private lateinit var supabaseKey: String
    private lateinit var githubRepo: String
    private lateinit var apkAssetName: String

    val isBackendConfigured: Boolean
        get() = supabaseUrl.startsWith("https://") && supabaseKey.isNotBlank()

    fun init(
        versionName: String,
        launcherActivity: Class<out Activity>,
        supabaseUrl: String,
        supabaseKey: String,
        githubRepo: String,
        apkAssetName: String,
    ) {
        this.versionName = versionName
        this.launcherActivity = launcherActivity
        this.supabaseUrl = supabaseUrl
        this.supabaseKey = supabaseKey
        this.githubRepo = githubRepo
        this.apkAssetName = apkAssetName
    }

    val http: HttpClient by lazy { HttpClient(OkHttp) }

    /** 서버 연결. 다른 서버로 바꾸려면 여기서 다른 StatusBackend 구현을 돌려주면 됩니다. */
    val backend: StatusBackend by lazy {
        check(isBackendConfigured) { "Supabase 주소와 키가 빌드에 들어있지 않아요" }
        SupabaseStatusBackend(supabaseUrl, supabaseKey)
    }

    val updates: UpdateChecker by lazy { UpdateChecker(http, githubRepo, apkAssetName) }
}
