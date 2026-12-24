package net.prototux.aare.ui.car

import aap_protobuf.service.sensorsource.message.SensorBatchOuterClass.SensorBatch
import aap_protobuf.service.sensorsource.message.SpeedDataOuterClass.SpeedData
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import net.prototux.aare.car.CarData
import net.prototux.aare.ui.theme.CarTheme
import org.junit.Rule
import org.junit.Test

/** The three-pane home screen on the usual car screens, drawn on the JVM (see tools/mockups.sh). */
class LiteMockups {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = screen(1280, 720), theme = "android:Theme.Material.NoActionBar")

    private fun screen(w: Int, h: Int) = DeviceConfig.PIXEL_5.copy(
        screenWidth = w, screenHeight = h, xdpi = 160, ydpi = 160, density = Density.MEDIUM,
        orientation = if (w > h) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT, softButtons = false,
        locale = "vi",
    )

    @Test fun drivingNight() = shot(1280, 720, night = true, driving = true)
    @Test fun parkedDay() = shot(1280, 720, night = false, driving = false, color = "red")
    @Test fun small() = shot(800, 480, night = true, driving = false, color = "blue")
    @Test fun portrait() = shot(720, 1280, night = true, driving = true, color = "white")

    private fun shot(w: Int, h: Int, night: Boolean, driving: Boolean, color: String = "silver") {
        paparazzi.unsafeUpdateConfig(deviceConfig = screen(w, h))
        CarData.update(SensorBatch.newBuilder().addSpeedData(SpeedData.newBuilder().setSpeedE3(if (driving) 16_700 else 0)).build())
        val state = CarUiState().apply {
            this.night = night
            liteHome = true
            liteCarColor = color
            drivingRestricted = driving
            val maps = app("maps", "Maps", CarAppKind.NAVIGATION, 0xFF34A853.toInt())
            val music = app("music", "Music", CarAppKind.MEDIA, 0xFFE8453C.toInt())
            apps += listOf(maps, music, app("phone", "Phone", CarAppKind.PHONE, 0xFF0F9D58.toInt()), app("settings", "Settings", CarAppKind.SETTINGS, 0xFF607D8B.toInt()))
            activeNavAppId = maps.id
            activeMediaAppId = music.id
            nowPlaying = NowPlaying(music.id, "Đường về nhà", "Nghệ sĩ mẫu", art(), playing = true, positionMs = 95_000, durationMs = 240_000, updatedAtMs = 0)
        }
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLiteVideo provides { m -> Box(m.background(Color.Black)) }) {
                CarTheme(night = night, theme = state.theme) {
                    CarShell(state, NoActions, appContent = { _, m -> MapStandIn(night, m) }, navMap = { _, m -> MapStandIn(night, m) })
                }
            }
        }
    }

    private fun app(id: String, label: String, kind: CarAppKind, color: Int): CarAppEntry {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        Canvas(b).drawCircle(48f, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        return CarAppEntry(id, "mock.$id", label, b, kind)
    }

    private fun art(): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val p = Paint().apply { shader = LinearGradient(0f, 0f, 256f, 256f, 0xFFFF7E5F.toInt(), 0xFF6A3093.toInt(), Shader.TileMode.CLAMP) }
        Canvas(b).drawRect(0f, 0f, 256f, 256f, p)
        return b
    }

    private object NoActions : CarActions {
        override fun openApp(app: CarAppEntry) = Unit
        override fun goHome() = Unit
        override fun openLauncher() = Unit
        override fun assistant() = Unit
        override fun mediaPlayPause() = Unit
        override fun mediaNext() = Unit
        override fun mediaPrevious() = Unit
        override fun dismissNotice(notice: CarNotice) = Unit
        override fun answerCall() = Unit
        override fun endCall() = Unit
        override fun navigateTo(place: String) = Unit
        override fun openBeside(app: CarAppEntry) = Unit
        override fun closeSplit() = Unit
        override fun commitSplitRatio(raw: Float) = Unit
        override fun focusPane(pane: CarPane) = Unit
        override fun runHomeAction(id: String) = Unit
    }
}
