package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppIconType(val value: Int, val aliasName: String) {
  TRANSPARENT(0, "echo.music.iad1tya.MainActivityTransparent"),
  CLEAN_SPIRAL(1, "echo.music.iad1tya.MainActivityCleanSpiral"),
  NAVY_CREAM(2, "echo.music.iad1tya.MainActivityNavyCream"),
  CRIMSON_BLUSH(3, "echo.music.iad1tya.MainActivityCrimsonBlush"),
  SUNSET_GRADIENT(4, "echo.music.iad1tya.MainActivitySunsetGradient"),
  OCEAN_GRADIENT(5, "echo.music.iad1tya.MainActivityOceanGradient"),
  AURORA_BACKGROUND(6, "echo.music.iad1tya.MainActivityAuroraBackground"),
  ELECTRIC_YELLOW(7, "echo.music.iad1tya.MainActivityElectricYellow"),
  TANGERINE(8, "echo.music.iad1tya.MainActivityTangerine"),
  EMERALD_MINT(9, "echo.music.iad1tya.MainActivityEmeraldMint"),
  PLUM_LAVENDER(10, "echo.music.iad1tya.MainActivityPlumLavender"),
  VINTAGE_SEPIA(11, "echo.music.iad1tya.MainActivityVintageSepia"),
}

object IconUtils {
  fun setIcon(context: Context, iconType: AppIconType) {
    val pm = context.packageManager
    AppIconType.entries.forEach { entry ->
      val component = ComponentName(context, entry.aliasName)
      val state =
        if (entry == iconType) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
      pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }
  }
}
