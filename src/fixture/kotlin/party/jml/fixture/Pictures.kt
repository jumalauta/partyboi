package party.jml.fixture

import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import kotlin.random.Random

/**
 * Pictures for the fixture, drawn here so that no file has to be kept in the repository: the same seed draws the same
 * picture on every run. Previews are made from them by the app itself (PreviewRepository), with no FFmpeg or Docker.
 */
object Pictures {
    /** A night sky over water, with lights: a photo or a screenshot of a demo. */
    fun scene(seed: Int, width: Int = 960, height: Int = 540): BufferedImage {
        val random = Random(seed)
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val hue = random.nextFloat()
        val sky = Color.getHSBColor(hue, 0.6f, 0.25f)
        val glow = Color.getHSBColor((hue + 0.08f) % 1f, 0.7f, 0.9f)
        val horizon = (height * (0.45 + random.nextDouble() * 0.2)).toInt()
        g.paint = GradientPaint(0f, 0f, sky, 0f, horizon.toFloat(), glow)
        g.fillRect(0, 0, width, horizon)
        g.paint = GradientPaint(0f, horizon.toFloat(), glow.darker(), 0f, height.toFloat(), Color(8, 10, 24))
        g.fillRect(0, horizon, width, height - horizon)
        // Stars
        g.color = Color(255, 255, 255, 180)
        repeat(60) { g.fillRect(random.nextInt(width), random.nextInt(horizon), 2, 2) }
        // Buildings and cranes on the shore
        g.color = Color(12, 14, 30)
        var x = 0
        while (x < width) {
            val w = 20 + random.nextInt(70)
            val h = 20 + random.nextInt(height / 4)
            g.fillRect(x, horizon - h, w, h)
            x += w + random.nextInt(12)
        }
        g.stroke = BasicStroke(4f)
        repeat(2) {
            val cx = random.nextInt(width)
            g.drawLine(cx, horizon, cx, horizon - height / 3)
            g.drawLine(cx - 30, horizon - height / 3, cx + 120, horizon - height / 3)
        }
        // Lights and their reflections
        repeat(30) {
            val lx = random.nextInt(width)
            val ly = horizon - random.nextInt(height / 5)
            val light = Color.getHSBColor(random.nextFloat(), 0.5f, 1f)
            g.color = light
            g.fillOval(lx, ly, 5, 5)
            g.color = Color(light.red, light.green, light.blue, 90)
            g.fillRect(lx + 1, horizon + (horizon - ly) / 2, 3, 10 + random.nextInt(40))
        }
        g.dispose()
        return image
    }

    /** Pixel art: drawn small with a palette of a few colours, then scaled up without smoothing. */
    fun pixelArt(seed: Int, width: Int = 320, height: Int = 200, scale: Int = 3): BufferedImage {
        val random = Random(seed)
        val small = scene(seed, width, height)
        val palette = List(16) { Color.getHSBColor(random.nextFloat(), 0.4f + random.nextFloat() * 0.6f, 0.2f + random.nextFloat() * 0.8f) }
        val image = BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until height) for (x in 0 until width) {
            val c = Color(small.getRGB(x, y))
            val nearest = palette.minBy { p -> sq(p.red - c.red) + sq(p.green - c.green) + sq(p.blue - c.blue) }
            for (dy in 0 until scale) for (dx in 0 until scale) image.setRGB(x * scale + dx, y * scale + dy, nearest.rgb)
        }
        return image
    }

    /** A sponsor's logo or a poster: a coloured plate with bands. */
    fun plate(seed: Int, width: Int, height: Int): BufferedImage {
        val random = Random(seed)
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color.getHSBColor(random.nextFloat(), 0.5f, 0.95f)
        g.fillRect(0, 0, width, height)
        repeat(5) {
            g.color = Color.getHSBColor(random.nextFloat(), 0.7f, 0.5f + random.nextFloat() * 0.4f)
            val r = height / 3 + random.nextInt(height / 2)
            g.fillOval(random.nextInt(width) - r / 2, random.nextInt(height) - r / 2, r, r)
        }
        g.dispose()
        return image
    }

    fun png(image: BufferedImage): ByteArray = encode(image, "png")
    fun jpeg(image: BufferedImage): ByteArray = encode(image, "jpg")

    /** A release archive: the program, an info file and a screenshot (the app finds the screenshot for the preview). */
    /** A zip entry dated on the party's first day, not now: the same archive bytes, and MD5, on every run. */
    private fun entry(name: String) = ZipEntry(name).apply { timeLocal = java.time.LocalDateTime.of(2026, 7, 24, 12, 0) }

    fun release(seed: Int, title: String, withScreenshot: Boolean = true): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(entry("${slug(title)}/${slug(title)}.exe"))
            zip.write(Random(seed).nextBytes(40_000))
            zip.closeEntry()
            zip.putNextEntry(entry("${slug(title)}/info.txt"))
            zip.write("$title\n\nReleased at Harbour Lights 2026.\n".toByteArray())
            zip.closeEntry()
            if (withScreenshot) {
                zip.putNextEntry(entry("${slug(title)}/screenshot.png"))
                zip.write(png(scene(seed)))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    /** Bytes that stand for a file the app does not look into, such as a tracker module or a video. */
    fun bytes(seed: Int, size: Int): ByteArray = Random(seed).nextBytes(size)

    private fun encode(image: BufferedImage, format: String): ByteArray =
        ByteArrayOutputStream().also { ImageIO.write(image, format, it) }.toByteArray()

    private fun sq(n: Int) = n * n
    fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
}
