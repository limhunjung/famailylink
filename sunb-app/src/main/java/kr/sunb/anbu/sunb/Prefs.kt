package kr.sunb.anbu.sunb

import android.content.Context
import androidx.core.content.edit

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("anbu", Context.MODE_PRIVATE)

    var deviceId: String?
        get() = sp.getString("device_id", null)
        set(v) = sp.edit { putString("device_id", v) }

    /** 같은 무활동 구간에 알림을 두 번 보내지 않으려고 기억해 둡니다. */
    var lastAlertKey: String?
        get() = sp.getString("last_alert", null)
        set(v) = sp.edit { putString("last_alert", v) }
}
