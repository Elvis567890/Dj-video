package com.serato.mobile

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.serato.mobile.audio.SeratoMixerEngine
import com.serato.mobile.state.SeratoTheme
import com.serato.mobile.video.MixRecorder

class MainActivity : ComponentActivity() {
    private lateinit var engine: SeratoMixerEngine
    private lateinit var recorder: MixRecorder

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        engine = SeratoMixerEngine(this)
        recorder = MixRecorder(this)

        setContent {
            val permLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {}

            LaunchedEffect(Unit) {
                val perms = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms += Manifest.permission.READ_MEDIA_AUDIO
                    perms += Manifest.permission.READ_MEDIA_VIDEO
                    perms += Manifest.permission.POST_NOTIFICATIONS
                } else {
                    perms += Manifest.permission.READ_EXTERNAL_STORAGE
                }
                permLauncher.launch(perms.toTypedArray())
            }

            MaterialTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SeratoTheme.Bg)
                ) {
                    SeratoMobileScreen(
                        engine = engine,
                        recorder = recorder
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        engine.release()
        try { recorder.stop() } catch (_: Throwable) {}
    }
}
