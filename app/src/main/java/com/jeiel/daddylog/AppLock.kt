package com.jeiel.daddylog

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RequiresApi

/** 기기의 화면 잠금(지문·얼굴·PIN)으로 앱을 연다. 앱이 비밀번호를 따로 갖지 않으므로 잊어버려 기록을 잃을 일이 없다. */
object AppLock {
    fun available(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    fun ask(activity: Activity, launcher: ActivityResultLauncher<Intent>, onUnlocked: () -> Unit) {
        // 화면 잠금을 없앤 기기에서는 물어볼 방법이 없다. 이때 막으면 기록을 영영 못 연다.
        if (!available(activity)) return onUnlocked()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) prompt(activity, onUnlocked)
        else {
            @Suppress("DEPRECATION")
            val intent = activity.getSystemService(KeyguardManager::class.java)
                .createConfirmDeviceCredentialIntent("두피케어기록 열기", null)
            if (intent == null) onUnlocked() else launcher.launch(intent)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun prompt(activity: Activity, onUnlocked: () -> Unit) {
        BiometricPrompt.Builder(activity)
            .setTitle("두피케어기록 열기")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
            .authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onUnlocked()
            })
    }
}
