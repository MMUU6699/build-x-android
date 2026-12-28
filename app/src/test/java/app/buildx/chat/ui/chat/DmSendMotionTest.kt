package app.buildx.chat.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DmSendMotionTest {
    private val field = Rect(20f, 210f, 300f, 240f)
    private val fallback = Offset(4f, 18f)

    @Test fun mirrorsAndScalesWithDensity() {
        val left = Rect(0f, 120f, 60f, 180f)
        val right = Rect(260f, 120f, 320f, 180f)
        assertEquals(Offset(108f, 75f), DmSendMotion.displacement(field, left, 1f, fallback))
        assertEquals(Offset(-108f, 75f), DmSendMotion.displacement(field, right, 1f, fallback))
        assertEquals(Offset(130f, 75f), DmSendMotion.displacement(field, left, 2f, fallback))
    }

    @Test fun avoidsLargeJumpsAndMissingLayout() {
        assertEquals(fallback, DmSendMotion.displacement(null, field, 1f, fallback))
        assertEquals(Offset(0f, 24f), DmSendMotion.displacement(
            field, Rect(0f, 0f, 250f, 195f), 1f, fallback
        ))
    }

    @Test fun keyboardAndTrayStayAtOneHeight() {
        for (keyboard in 0..920 step 10) {
            assertEquals(920, keyboard + dmTrayVisibleHeight(920, keyboard, 1800))
        }
        assertEquals(0, dmTrayVisibleHeight(920, 980, 1000))
        assertEquals(400, dmTrayVisibleHeight(920, -30, 400))
    }

    @Test fun timestampsSurviveHistoryCacheEviction() {
        for (second in 0L..2100L) {
            val iso = java.time.Instant.ofEpochSecond(second).toString()
            assertEquals(second * 1000, ChatMessageMapper.parseInstantMillis(iso))
        }
        assertEquals(0L, ChatMessageMapper.parseInstantMillis("1970-01-01T00:00:00Z"))
        assertEquals(null, ChatMessageMapper.parseInstantMillis("invalid"))
    }

    @Test fun settlesAtActualSize() {
        assertEquals(0.94f, DmSendMotion.scale(0f), 0.0001f)
        assertEquals(1f, DmSendMotion.scale(1f), 0f)
        for (i in 0..100) assertTrue(DmSendMotion.scale(i / 100f) in 0.939f..1.005f)
    }
}
