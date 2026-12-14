package cn.campora.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes

/**
 * Supported launcher icon styles for Campora.
 */
enum class AppIconOption(
    val id: String,
    val label: String,
    val aliasClassName: String,
    @DrawableRes val previewRes: Int,
    @DrawableRes val launcherRes: Int
) {
    DARK(
        id = "dark",
        label = "深色",
        aliasClassName = "cn.campora.app.LauncherDark",
        previewRes = R.drawable.icon_preview_dark,
        launcherRes = R.mipmap.ic_launcher
    ),
    LIGHT(
        id = "light",
        label = "浅色",
        aliasClassName = "cn.campora.app.LauncherLight",
        previewRes = R.drawable.icon_preview_light,
        launcherRes = R.mipmap.ic_launcher_light
    );

    companion object {
        fun fromId(id: String?): AppIconOption = entries.firstOrNull { it.id == id } ?: DARK
    }
}

/**
 * Ordered alias update plan: enable [enableAlias] first so a valid launcher entry always exists,
 * then disable [disableAliases].
 */
data class IconTransition(
    val enableAlias: String,
    val disableAliases: List<String>
)

internal fun resolveIconTransition(active: AppIconOption, desired: AppIconOption): IconTransition? {
    if (active == desired) return null
    return IconTransition(
        enableAlias = desired.aliasClassName,
        disableAliases = AppIconOption.entries.filter { it != desired }.map { it.aliasClassName }
    )
}

/**
 * Defers launcher activity-alias updates until [applyStagedIfNeeded] is called in Activity.onStop(),
 * preventing launchers/OEM systems from prematurely killing the visible Settings UI.
 */
object AppIconSwitcher {
    @Volatile
    private var staged: AppIconOption? = null

    fun currentActive(context: Context): AppIconOption {
        val pm = context.packageManager
        val pkg = context.packageName
        val lightState = pm.getComponentEnabledSetting(ComponentName(pkg, AppIconOption.LIGHT.aliasClassName))
        if (lightState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            return AppIconOption.LIGHT
        }
        val darkState = pm.getComponentEnabledSetting(ComponentName(pkg, AppIconOption.DARK.aliasClassName))
        if (darkState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            darkState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        ) {
            return AppIconOption.DARK
        }
        return AppIconOption.DARK
    }

    fun stage(option: AppIconOption) {
        staged = option
    }

    fun clearStaged() {
        staged = null
    }

    fun applyStagedIfNeeded(context: Context): Boolean {
        val target = staged ?: return false
        staged = null
        val transition = resolveIconTransition(currentActive(context), target) ?: return false
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            if(Build.VERSION.SDK_INT>=33) {
                pm.setComponentEnabledSettings(
                    listOf(PackageManager.ComponentEnabledSetting(
                        ComponentName(pkg, transition.enableAlias),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
                    )) + transition.disableAliases.map { alias ->
                        PackageManager.ComponentEnabledSetting(ComponentName(pkg,alias),
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP)
                    }
                )
            } else {
                pm.setComponentEnabledSetting(ComponentName(pkg,transition.enableAlias),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP)
                transition.disableAliases.forEach { alias ->
                    pm.setComponentEnabledSetting(ComponentName(pkg,alias),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP)
                }
            }
            true
        }.getOrElse { staged=target; false }
    }
}
