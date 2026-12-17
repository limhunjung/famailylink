package kr.sunb.anbu.sunb

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.common.TimeText
import kr.sunb.anbu.common.ui.UpdateBanner
import kr.sunb.anbu.core.DeviceStatus
import kr.sunb.anbu.core.InactivityPolicy
import kr.sunb.anbu.core.InactivityVerdict
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { SunbScreen() }
            }
        }
    }
}

@Composable
private fun SunbScreen() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var deviceId by remember { mutableStateOf(prefs.deviceId) }

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("부모님 안부", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (!AppConfig.isBackendConfigured) {
            Text("이 빌드에는 서버 설정이 빠져 있어요.", color = MaterialTheme.colorScheme.error)
        }
        UpdateBanner()
        val id = deviceId
        if (id == null) {
            PairCard { newId -> prefs.deviceId = newId; deviceId = newId }
        } else {
            StatusCard(id)
            TextButton(onClick = { prefs.deviceId = null; prefs.lastAlertKey = null; deviceId = null }) {
                Text("연결 끊고 다른 코드 넣기")
            }
        }
        Text("버전 ${AppConfig.versionName}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PairCard(onPaired: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("부모님 폰의 연결 코드를 넣어 주세요", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = code, onValueChange = { code = it }, singleLine = true,
                label = { Text("예: ABCD-EFGH") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            )
            Button(enabled = !busy && code.isNotBlank(), onClick = {
                busy = true; error = null
                scope.launch {
                    runCatching { AppConfig.backend.pair(code) }
                        .onSuccess(onPaired)
                        .onFailure { error = "연결하지 못했어요. 코드를 다시 확인해 주세요." }
                    busy = false
                }
            }) { Text(if (busy) "연결 중…" else "연결") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun StatusCard(deviceId: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<DeviceStatus?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var requesting by remember { mutableStateOf(false) }

    suspend fun refresh() {
        runCatching { AppConfig.backend.fetchStatus(deviceId) }
            .onSuccess { status = it; message = null }
            .onFailure { message = "상태를 불러오지 못했어요." }
    }
    LaunchedEffect(deviceId) { refresh() }

    val now = Clock.System.now()
    val s = status
    val verdict = InactivityPolicy.evaluate(s, now)

    Card(
        Modifier.fillMaxWidth(),
        colors = if (verdict is InactivityVerdict.Inactive)
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (verdict) {
                    InactivityVerdict.Ok -> "잘 쓰고 계세요"
                    InactivityVerdict.NoData -> "아직 받은 정보가 없어요"
                    is InactivityVerdict.Inactive -> "화면이 ${TimeText.duration(verdict.idleFor)} 동안 안 켜졌어요"
                },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            )
            Line("마지막 화면 켜짐", "${TimeText.ago(s?.lastScreenOn, now)} · ${TimeText.clock(s?.lastScreenOn)}")
            Line("마지막 잠금 해제", "${TimeText.ago(s?.lastUnlock, now)} · ${TimeText.clock(s?.lastUnlock)}")
            Line("폰 신호", TimeText.ago(s?.lastHeartbeat, now))
            Line("배터리", s?.batteryPct?.let { "$it%" } ?: "-")
            val locatedText = if (s == null || s.latitude == null) "기록 없음"
            else TimeText.ago(s.locatedAt, now) + (s.accuracyM?.let { " · 오차 약 ${it.toInt()}m" } ?: "")
            Line("위치", locatedText)
            s?.appVersion?.let { Line("부모님 앱 버전", it) }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { scope.launch { refresh() } }) { Text("새로고침") }
        Button(enabled = !requesting, onClick = {
            requesting = true
            message = "부모님 폰에 위치를 요청했어요…"
            scope.launch {
                val before = status?.locatedAt
                runCatching { AppConfig.backend.requestLocation(deviceId) }
                    .onFailure { message = "요청을 보내지 못했어요." }
                    .onSuccess {
                        // 부모님 폰이 새 위치를 올릴 때까지 최대 1분 기다립니다.
                        repeat(20) {
                            delay(3.seconds)
                            refresh()
                            if (status?.locatedAt != null && status?.locatedAt != before) {
                                message = "새 위치를 받았어요."
                                return@onSuccess
                            }
                        }
                        message = "1분 안에 답이 없었어요. 부모님 폰이 절전 중이거나 인터넷이 끊겼을 수 있어요."
                    }
                requesting = false
            }
        }) { Text(if (requesting) "기다리는 중…" else "지금 위치 요청") }
    }
    val lat = s?.latitude
    val lng = s?.longitude
    if (lat != null && lng != null) {
        OutlinedButton(onClick = {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=" + Uri.encode("$lat,$lng(부모님)"))))
        }) { Text("지도에서 보기") }
    }
    message?.let { Text(it) }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
