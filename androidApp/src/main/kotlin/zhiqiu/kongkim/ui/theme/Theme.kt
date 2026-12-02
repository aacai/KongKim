package zhiqiu.kongkim.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import zhiqiu.applewidgets.kmp.oink.theme.OinkTheme
import zhiqiu.applewidgets.kmp.oink.theme.oinkDarkColors
import zhiqiu.applewidgets.kmp.oink.theme.oinkLightColors

/** 沿用原来的青松色，换成 Oink 主题令牌 */
private val LightAccent = Color(0xFF2F6A4F)
private val DarkAccent = Color(0xFF96D5B3)

@Composable
fun KongKimTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    OinkTheme(
        colors = if (darkTheme) {
            oinkDarkColors(DarkAccent)
        } else {
            oinkLightColors(LightAccent)
        },
        content = content,
    )
}
