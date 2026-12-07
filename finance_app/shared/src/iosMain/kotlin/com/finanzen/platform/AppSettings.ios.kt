package com.finanzen.platform

import androidx.compose.runtime.Composable

// ponytail: abrir UIApplication.openSettingsURLString cuando se pruebe en un Mac.
@Composable
actual fun rememberOpenNotificationSettings(): (() -> Unit)? = null
