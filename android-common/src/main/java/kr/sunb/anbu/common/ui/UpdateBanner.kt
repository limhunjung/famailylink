package kr.sunb.anbu.common.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.common.UpdateInstaller
import kr.sunb.anbu.core.AvailableUpdate

/** 새 버전이 있으면 보이는 카드. 버튼을 누르면 내려받아 설치 화면을 엽니다. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<AvailableUpdate?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { update = UpdateInstaller.check() }

    val u = update ?: return
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("새 버전 ${u.version}이 있어요 (지금 ${AppConfig.versionName})", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Button(enabled = !busy, onClick = {
                if (!UpdateInstaller.ensureInstallAllowed(ctx)) return@Button
                busy = true
                error = null
                scope.launch {
                    runCatching { UpdateInstaller.downloadAndInstall(ctx, u) }
                        .onFailure { error = "내려받지 못했어요: ${it.message}" }
                    busy = false
                }
            }) { Text(if (busy) "내려받는 중…" else "업데이트") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
