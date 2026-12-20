package com.v2ray.ang.ui

import android.app.Activity
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
// VERIFY these two import paths with "Go to file".
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.handler.AutoConnectManager
import kotlinx.coroutines.launch

/** Minimal launcher screen: subscription link field + one button (refresh, pick fastest, connect). */
class SimpleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) { SimpleScreen() }
            }
        }
    }
}

private enum class Phase { IDLE, WORKING, CONNECTED }

@Composable
private fun SimpleScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(Phase.IDLE) }
    var message by remember { mutableStateOf("لینک اشتراک را وارد کنید") }
    var link by remember { mutableStateOf(AutoConnectManager.getSubscriptionUrl()) }

    fun connect() {
        phase = Phase.WORKING
        message = "در حال دریافت و تست سرورها..."
        scope.launch {
            val guid = AutoConnectManager.refreshAndSelectFastest(context)
            if (guid == null) {
                phase = Phase.IDLE
                message = "هیچ سروری پاسخ نداد"
                return@launch
            }
            try {
                LauncherManager.startService(context, guid)
                phase = Phase.CONNECTED
                message = "متصل شد"
            } catch (e: Exception) {
                phase = Phase.IDLE
                message = "اتصال ناموفق بود"
            }
        }
    }

    val vpnPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            connect()
        } else {
            message = "مجوز VPN داده نشد"
        }
    }

    fun onButtonTap() {
        when (phase) {
            Phase.WORKING -> Unit
            Phase.CONNECTED -> {
                LauncherManager.stopService(context)
                phase = Phase.IDLE
                message = "قطع شد"
            }
            Phase.IDLE -> {
                if (!AutoConnectManager.isValidUrl(link)) {
                    message = "لینک معتبر نیست (باید با http شروع شود)"
                    return
                }
                AutoConnectManager.saveSubscriptionUrl(link)
                val intent = VpnService.prepare(context)
                if (intent == null) connect() else vpnPermission.launch(intent)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = message, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            label = { Text("لینک اشتراک") },
            singleLine = true,
            enabled = phase == Phase.IDLE,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { onButtonTap() },
            enabled = phase != Phase.WORKING,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                when (phase) {
                    Phase.IDLE -> "اتصال"
                    Phase.WORKING -> "صبر کنید..."
                    Phase.CONNECTED -> "قطع اتصال"
                }
            )
        }
    }
}

