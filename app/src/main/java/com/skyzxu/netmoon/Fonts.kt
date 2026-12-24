package com.skyzxu.netmoon

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

fun appTypography(c: Context): Typography {
    val name = "misans_semibold.ttf"
    val family = if (c.assets.list("")?.contains(name) == true)
        FontFamily(Font(name, c.assets, weight = FontWeight.SemiBold))
    else FontFamily.Default
    fun TextStyle.mi() = copy(fontFamily = family, fontWeight = FontWeight.SemiBold)
    return Typography().run {
        copy(
            displayLarge = displayLarge.mi(), displayMedium = displayMedium.mi(), displaySmall = displaySmall.mi(),
            headlineLarge = headlineLarge.mi(), headlineMedium = headlineMedium.mi(), headlineSmall = headlineSmall.mi(),
            titleLarge = titleLarge.mi(), titleMedium = titleMedium.mi(), titleSmall = titleSmall.mi(),
            bodyLarge = bodyLarge.mi(), bodyMedium = bodyMedium.mi(), bodySmall = bodySmall.mi(),
            labelLarge = labelLarge.mi(), labelMedium = labelMedium.mi(), labelSmall = labelSmall.mi()
        )
    }
}
