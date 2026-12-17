package kr.sunb.anbu.sunb

import android.app.Application
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.common.UpdateInstaller

class SunbApp : Application() {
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
        InactivityWorker.schedule(this)
        UpdateInstaller.scheduleDailyCheck(this)
    }
}
