package com.dawrak.app.core

import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    ARABIC("ar", true),
    ENGLISH("en", false);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ARABIC
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ARABIC }
val LocalDawrakResources = staticCompositionLocalOf<Resources?> { null }

@Composable
fun ProvideDawrakLocale(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val localizedResources = remember(context, language) {
        val locale = Locale(language.code)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        context.createConfigurationContext(config).resources
    }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalDawrakResources provides localizedResources,
        LocalLayoutDirection provides layoutDirection,
        content = content
    )
}

@Composable
@ReadOnlyComposable
fun dawrakString(@StringRes resId: Int): String {
    val res = LocalDawrakResources.current ?: LocalContext.current.resources
    return res.getString(resId)
}

@Composable
@ReadOnlyComposable
fun dawrakString(@StringRes resId: Int, vararg formatArgs: Any): String {
    val res = LocalDawrakResources.current ?: LocalContext.current.resources
    return res.getString(resId, *formatArgs)
}
