package com.finanzen.platform

import androidx.compose.runtime.Composable

/**
 * Abre los ajustes de notificaciones de la app en el sistema. Null donde no hay a dónde llevar
 * (escritorio; iOS hasta que se conecte UIApplication.openSettingsURLString): ahí no se muestra el botón.
 */
@Composable
expect fun rememberOpenNotificationSettings(): (() -> Unit)?
