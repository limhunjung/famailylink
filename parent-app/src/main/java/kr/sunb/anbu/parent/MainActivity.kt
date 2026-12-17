package kr.sunb.anbu.parent

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.common.ui.UpdateBanner
import kr.sunb.anbu.core.PairCode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { ParentScreen() }
            }
        }
    }
}

@SuppressLint("BatteryLife")
@Composable
private fun ParentScreen() {
    val ctx = LocalContext.current
    // 화면으로 돌아올 때마다 권한 상태를 다시 읽습니다.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val notif = remember(tick) { Permissions.notifications(ctx) }
    val loc = remember(tick) { Permissions.location(ctx) }
    val bgLoc = remember(tick) { Permissions.backgroundLocation(ctx) }
    val battery = remember(tick) { Permissions.batteryUnrestricted(ctx) }
    val ready = loc && bgLoc

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val askLoc = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val askBg = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    var pairCode by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        MonitorService.start(ctx)
        if (!AppConfig.isBackendConfigured) return@LaunchedEffect
        runCatching { AppConfig.backend.registerDevice(null) }
            .onSuccess { pairCode = it.pairCode; error = null }
            .onFailure { error = "서버에 연결하지 못했어요. 인터넷을 확인해 주세요." }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("안부 (부모님 폰)", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        if (!AppConfig.isBackendConfigured) {
            Text("이 빌드에는 서버 설정이 빠져 있어요. 새 버전으로 다시 설치해 주세요.", color = MaterialTheme.colorScheme.error)
        }

        UpdateBanner()

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("처음 한 번만 설정해 주세요", style = MaterialTheme.typography.titleMedium)
                if (Build.VERSION.SDK_INT >= 33) {
                    Step("1. 알림 허용", notif) { askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }
                Step("2. 위치 허용", loc) {
                    askLoc.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                Step("3. 위치를 '항상 허용'으로", bgLoc, enabled = loc) {
                    askBg.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
                Step("4. 배터리 사용 제한 없음", battery) {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            }
        }

        if (ready) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("연결 코드", style = MaterialTheme.typography.titleMedium)
                    Text(
                        pairCode?.let(PairCode::pretty) ?: "불러오는 중…",
                        fontSize = 36.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                    )
                    Text("SunB님 폰의 안부 앱에 이 코드를 넣으면 연결돼요.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("설정이 끝났어요. 이제 앱을 닫아도 돼요. 위쪽 알림줄에 '안부 확인 중'이 보이면 잘 돌고 있는 거예요.")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("버전 ${AppConfig.versionName}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Step(label: String, done: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        if (done) Text("완료 ✓", color = MaterialTheme.colorScheme.primary)
        else if (enabled) Button(onClick = onClick) { Text("설정") }
        else OutlinedButton(onClick = {}, enabled = false) { Text("설정") }
    }
}
