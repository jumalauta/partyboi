package party.jml

import arrow.core.right
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import party.jml.partyboi.infoscreen.slides.WifiSlide
import party.jml.partyboi.qrcode.QR_MODULE_PX
import party.jml.partyboi.qrcode.QR_QUIET_ZONE_PX
import party.jml.partyboi.qrcode.QrCode
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QrCodeImageTest : PartyboiTester {
    // A code has a white margin of four squares around it, so a reader finds it on the info screen's dark background
    @Test
    fun testCodeHasQuietZone() = test {
        setupServices { Unit.right() }
        val src = QrCode.imageSrc(WifiSlide("Wi-Fi", "Winterfarjan").code())
        val response = it.client.get(src)
        assertEquals(HttpStatusCode.OK, response.status)
        val image = ImageIO.read(ByteArrayInputStream(response.bodyAsBytes()))

        fun isWhite(x: Int, y: Int) = (image.getRGB(x, y) and 0xFFFFFF) == 0xFFFFFF
        val inMargin = (0 until image.width).flatMap { x -> (0 until image.height).map { y -> x to y } }
            .filter { (x, y) ->
                x < QR_QUIET_ZONE_PX || y < QR_QUIET_ZONE_PX ||
                    x >= image.width - QR_QUIET_ZONE_PX || y >= image.height - QR_QUIET_ZONE_PX
            }
        assertTrue(inMargin.all { (x, y) -> isWhite(x, y) }, "The margin is white all round")
        // The code's corner square starts where the margin ends, within one square (its corners are rounded)
        val firstDark = (0 until minOf(image.width, image.height)).first { i -> !isWhite(i, i) }
        assertTrue(firstDark in QR_QUIET_ZONE_PX until QR_QUIET_ZONE_PX + QR_MODULE_PX, "The code starts at $firstDark px")
    }
}
