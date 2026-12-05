package com.poriai.app

import androidx.compose.runtime.Composable

// Temporary guest mode: Gmail sign-in is hidden while authentication is being deferred.
@Composable
fun PoriRoot(onSpeak: (String) -> Unit, onVoicePitchChange: (Float) -> Unit) {
    PoriApp(
        onSpeak = onSpeak,
        onVoicePitchChange = onVoicePitchChange,
        accessToken = "",
        accountEmail = "guest",
        onLogout = {}
    )
}
