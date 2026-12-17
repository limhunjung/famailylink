package kr.sunb.anbu.parent

import android.app.Application
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.common.UpdateInstaller

class ParentApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppConfig.init(
            versionName = BuildConfig.VERSION_NAME,
            launcherActivity = MainActivity::class.java,
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
            githubRepo = BuildConfig.GITHUB_REPO,
            apkAssetName = BuildConfig.APK_ASSET,
        )
        HeartbeatWorker.schedule(this)
        UpdateInstaller.scheduleDailyCheck(this)
    }
}
