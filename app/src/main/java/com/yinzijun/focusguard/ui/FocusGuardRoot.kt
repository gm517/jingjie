package com.yinzijun.focusguard.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.security.AppLock
import com.yinzijun.focusguard.ui.adaptive.AppScaffold
import com.yinzijun.focusguard.ui.lock.LockScreen
import com.yinzijun.focusguard.ui.onboarding.OnboardingScreen

@Composable
fun FocusGuardRoot() {
    var onboarded by remember { mutableStateOf(Prefs.onboarded) }
    val unlocked by AppLock.unlocked.collectAsState()
    val locked = Prefs.hasPasscode && !unlocked

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when {
            locked -> LockScreen()
            onboarded -> AppScaffold(
                onReplayOnboarding = {
                    Prefs.onboarded = false
                    onboarded = false
                }
            )
            else -> OnboardingScreen(
                onDone = {
                    Prefs.onboarded = true
                    onboarded = true
                }
            )
        }
    }
}