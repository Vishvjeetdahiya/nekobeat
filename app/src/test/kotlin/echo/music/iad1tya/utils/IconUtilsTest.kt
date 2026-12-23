package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class IconUtilsTest {
  @Test
  fun appIconTypesHaveUniquePersistedValues() {
    val values = AppIconType.entries.map { it.value }
    assertEquals(12, values.size)
    assertEquals(values.size, values.toSet().size)
    assertEquals(10, AppIconType.PLUM_LAVENDER.value)
  }

  @Test
  fun setIconEnablesOnlySelectedAlias() {
    val context = RuntimeEnvironment.getApplication()
    val pm = context.packageManager

    IconUtils.setIcon(context, AppIconType.SUNSET_GRADIENT)

    val sunsetComponent = ComponentName(context, AppIconType.SUNSET_GRADIENT.aliasName)
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(sunsetComponent),
    )
    AppIconType.entries
      .filter { it != AppIconType.SUNSET_GRADIENT }
      .forEach { other ->
        assertEquals(
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          pm.getComponentEnabledSetting(ComponentName(context, other.aliasName)),
        )
      }

    IconUtils.setIcon(context, AppIconType.PLUM_LAVENDER)
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(ComponentName(context, AppIconType.PLUM_LAVENDER.aliasName)),
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(sunsetComponent),
    )
  }
}
