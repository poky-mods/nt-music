package bin.nt.plus.music.player

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import java.util.Random
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

internal class SmokeStyle private constructor() {

    val colors = IntArray(COLOR_COUNT)
    var night = false
    var baseCenter = 0
    var baseMid = 0
    var baseEdge = 0
    var vortex = 1f
    var timeScale = 1f
    val clouds = Array(CLOUD_COUNT) { Cloud() }
    val streamers = Array(STREAMER_COUNT) { Streamer() }
    val accents = Array(ACCENT_COUNT) { Accent() }

    lateinit var textures: Array<Array<Bitmap>>

    class Cloud {
        var color = 0
        var variant = 0
        var orbit = 0f
        var phase = 0f
        var speed = 0f
        var wobFreq = 0f
        var wobAmp = 0f
        var wobPhase = 0f
        var size = 0f
        var alpha = 0f
        var breathFreq = 0f
        var breathPhase = 0f
        var spin = 0f
        var rot0 = 0f
    }

    class Streamer {
        var colorA = 0
        var colorB = 0
        var variant = 0
        var r0 = 0f
        var r1 = 0f
        var angle = 0f
        var speed = 0f
        var wobAmp = 0f
        var wobFreq = 0f
        var wobPhase = 0f
        var span = 0f
        var bendAmp = 0f
        var bendK = 0f
        var bendFreq = 0f
        var bendPhase = 0f
        var size = 0f
        var alpha = 0f
        var count = 0
        var pulseAmp = 0f
        var pulseFreq = 0f
        var pulsePhase = 0f
        var stretch = 1f
        var flowFreq = 0f
        var flowPhase = 0f
    }

    class Accent {
        var color = 0
        var variant = 0
        var r0 = 0f
        var r1 = 0f
        var angle = 0f
        var speed = 0f
        var wobAmp = 0f
        var wobFreq = 0f
        var wobPhase = 0f
        var span = 0f
        var bendAmp = 0f
        var bendK = 0f
        var bendFreq = 0f
        var bendPhase = 0f
        var size = 0f
        var alpha = 0f
        var count = 0
        var pulseAmp = 0f
        var pulseFreq = 0f
        var pulsePhase = 0f
        var stretch = 1f
        var flowFreq = 0f
        var flowPhase = 0f
    }

    companion object {
        const val COLOR_COUNT = 6
        const val VARIANT_COUNT = 3
        private const val TEXTURE_SIZE = 64
        private const val CLOUD_COUNT = 16
        private const val STREAMER_COUNT = 9
        private const val ACCENT_COUNT = 6
        private val TWO_PI = (PI * 2.0).toFloat()
        private const val CACHE_LIMIT = 12

        private val SCHEMES = arrayOf(
            floatArrayOf(186f, 224f, 265f, 310f, 340f),
            floatArrayOf(200f, 244f, 286f, 328f, 18f),
            floatArrayOf(158f, 190f, 226f, 276f, 318f),
            floatArrayOf(18f, 338f, 300f, 262f, 222f),
            floatArrayOf(44f, 10f, 336f, 292f, 236f),
            floatArrayOf(272f, 314f, 354f, 24f, 52f),
            floatArrayOf(148f, 176f, 206f, 262f, 302f),
            floatArrayOf(226f, 198f, 168f, 298f, 332f),
            floatArrayOf(316f, 280f, 236f, 200f, 166f),
            floatArrayOf(4f, 330f, 286f, 232f, 192f),
        )

        private val masks: Array<FloatArray> by lazy {
            Array(VARIANT_COUNT) { buildMask(1000 + it * 97) }
        }

        private val cache = object : LruCache<String, SmokeStyle>(CACHE_LIMIT) {}

        fun forKey(key: String, night: Boolean = false): SmokeStyle {
            val normalized = key.ifEmpty { DEFAULT_KEY }
            val cacheKey = (if (night) "n|" else "d|") + normalized
            cache.get(cacheKey)?.let { return it }
            val style = build(normalized, night)
            cache.put(cacheKey, style)
            return style
        }

        private const val DEFAULT_KEY = "nt-music"

        private fun build(key: String, night: Boolean): SmokeStyle {
            val seed = fnv1a(key)
            val rng = Random(seed.toLong() and 0xFFFFFFFFL)
            val style = SmokeStyle()
            style.night = night

            val scheme = SCHEMES[rng.nextInt(SCHEMES.size)]
            val shift = rng.nextFloat() * 360f
            for (i in style.colors.indices) {
                val hue = if (i < 5) {
                    scheme[i] + shift
                } else {
                    scheme[2] + shift + rng.nextFloat() * 40f
                }
                val tone = rng.nextFloat()
                val depth = rng.nextFloat()
                style.colors[i] = when {
                    i >= 5 && night -> hsv(hue, 0.16f + tone * 0.14f, 1f)
                    i >= 5 -> hsv(hue, 0.86f + tone * 0.14f, 0.58f + depth * 0.20f)
                    night -> hsv(hue, 0.66f + tone * 0.26f, 0.84f + depth * 0.16f)
                    else -> hsv(hue, 0.84f + tone * 0.14f, 0.88f + depth * 0.14f)
                }
            }

            val baseTone = rng.nextFloat()
            val baseDepth = rng.nextFloat()
            val rimTone = rng.nextFloat()
            if (night) {
                style.baseCenter = hsv(scheme[2] + shift, 0.58f, 0.22f + baseTone * 0.09f)
                style.baseMid = hsv(scheme[0] + shift, 0.66f, 0.115f + baseDepth * 0.045f)
                style.baseEdge = hsv(scheme[1] + shift, 0.60f, 0.05f + rimTone * 0.03f)
            } else {
                style.baseCenter = hsv(scheme[2] + shift, 0.05f + baseTone * 0.05f, 0.998f)
                style.baseMid = hsv(scheme[0] + shift, 0.10f + baseDepth * 0.08f, 0.975f - baseDepth * 0.015f)
                style.baseEdge = hsv(scheme[1] + shift, 0.24f + rimTone * 0.12f, 0.92f - rimTone * 0.04f)
            }
            style.vortex = if (rng.nextFloat() < 0.72f) 1f else -1f
            style.timeScale = 0.8f + rng.nextFloat() * 0.45f

            val order = IntArray(5) { it }
            for (i in order.size - 1 downTo 1) {
                val j = rng.nextInt(i + 1)
                val tmp = order[i]
                order[i] = order[j]
                order[j] = tmp
            }
            val cloudRing = CLOUD_COUNT / 2
            val cloudSlot = TWO_PI / cloudRing
            val cloudBase = rng.nextFloat() * TWO_PI
            for (i in 0 until CLOUD_COUNT) {
                val c = style.clouds[i]
                c.color = order[i % order.size]
                c.variant = i % VARIANT_COUNT
                val k = i / 2
                if (i % 2 == 0) {
                    c.orbit = 0.64f + ((k + rng.nextFloat() * 0.9f) / cloudRing) * 0.36f
                    c.phase = (k + rng.nextFloat() * 0.9f) * cloudSlot + cloudBase
                    c.alpha = 0.30f + rng.nextFloat() * 0.14f
                } else {
                    c.orbit = 0.05f + ((k + rng.nextFloat() * 0.9f) / cloudRing) * 0.52f
                    c.phase = (k + rng.nextFloat() * 0.9f) * cloudSlot + cloudBase + cloudSlot * 0.5f
                    c.alpha = 0.16f + rng.nextFloat() * 0.10f
                }
                c.speed = (0.045f + rng.nextFloat() * 0.07f) * style.vortex
                c.wobFreq = 0.13f + rng.nextFloat() * 0.18f
                c.wobAmp = 0.09f + rng.nextFloat() * 0.12f
                c.wobPhase = rng.nextFloat() * TWO_PI
                c.size = 1.05f + rng.nextFloat() * 0.45f + c.orbit * 0.55f
                c.breathFreq = 0.11f + rng.nextFloat() * 0.16f
                c.breathPhase = rng.nextFloat() * TWO_PI
                c.spin = (0.05f + rng.nextFloat() * 0.09f) * style.vortex
                c.rot0 = rng.nextFloat() * TWO_PI
            }

            val streamSlot = TWO_PI / STREAMER_COUNT
            val streamBase = rng.nextFloat() * TWO_PI
            for (i in 0 until STREAMER_COUNT) {
                val s = style.streamers[i]
                s.colorA = rng.nextInt(5)
                s.colorB = (s.colorA + 1 + rng.nextInt(3)) % 5
                s.variant = rng.nextInt(VARIANT_COUNT)
                s.r0 = 0.03f + rng.nextFloat() * 0.22f
                s.r1 = 0.86f + rng.nextFloat() * 0.22f
                s.angle = (i + rng.nextFloat() * 0.9f) * streamSlot + streamBase
                s.speed = (0.055f + rng.nextFloat() * 0.10f) * style.vortex
                s.wobAmp = 0.12f + rng.nextFloat() * 0.22f
                s.wobFreq = 0.09f + rng.nextFloat() * 0.13f
                s.wobPhase = rng.nextFloat() * TWO_PI
                s.span = 0.9f + rng.nextFloat() * 1.4f
                s.bendAmp = 0.06f + rng.nextFloat() * 0.13f
                s.bendK = 1.0f + rng.nextFloat() * 1.6f
                s.bendFreq = 0.09f + rng.nextFloat() * 0.15f
                s.bendPhase = rng.nextFloat() * TWO_PI
                s.size = 0.17f + rng.nextFloat() * 0.11f
                s.alpha = 0.09f + rng.nextFloat() * 0.075f
                s.count = 16 + rng.nextInt(4)
                s.pulseAmp = 0.03f + rng.nextFloat() * 0.06f
                s.pulseFreq = 0.07f + rng.nextFloat() * 0.09f
                s.pulsePhase = rng.nextFloat() * TWO_PI
                s.stretch = 1.18f + rng.nextFloat() * 0.28f
                s.flowFreq = 0.22f + rng.nextFloat() * 0.25f
                s.flowPhase = rng.nextFloat() * TWO_PI
            }

            val accentSlot = TWO_PI / ACCENT_COUNT
            val accentBase = rng.nextFloat() * TWO_PI
            for (i in 0 until ACCENT_COUNT) {
                val a = style.accents[i]
                a.color = if (i % 2 == 0) 5 else rng.nextInt(5)
                a.variant = rng.nextInt(VARIANT_COUNT)
                a.r0 = 0.10f + rng.nextFloat() * 0.42f
                a.r1 = 0.86f + rng.nextFloat() * 0.20f
                a.angle = (i + rng.nextFloat() * 0.9f) * accentSlot + accentBase
                a.speed = (0.08f + rng.nextFloat() * 0.14f) * style.vortex
                a.wobAmp = 0.12f + rng.nextFloat() * 0.22f
                a.wobFreq = 0.11f + rng.nextFloat() * 0.15f
                a.wobPhase = rng.nextFloat() * TWO_PI
                a.span = 0.8f + rng.nextFloat() * 1.3f
                a.bendAmp = 0.05f + rng.nextFloat() * 0.11f
                a.bendK = 1.0f + rng.nextFloat() * 1.8f
                a.bendFreq = 0.12f + rng.nextFloat() * 0.18f
                a.bendPhase = rng.nextFloat() * TWO_PI
                a.size = 0.07f + rng.nextFloat() * 0.06f
                a.alpha = 0.11f + rng.nextFloat() * 0.11f
                a.count = 12 + rng.nextInt(3)
                a.pulseAmp = 0.03f + rng.nextFloat() * 0.05f
                a.pulseFreq = 0.09f + rng.nextFloat() * 0.10f
                a.pulsePhase = rng.nextFloat() * TWO_PI
                a.stretch = 1.3f + rng.nextFloat() * 0.35f
                a.flowFreq = 0.25f + rng.nextFloat() * 0.25f
                a.flowPhase = rng.nextFloat() * TWO_PI
            }

            style.textures = Array(COLOR_COUNT) { colorIndex ->
                Array(VARIANT_COUNT) { variant ->
                    tint(masks[variant], style.colors[colorIndex])
                }
            }
            return style
        }

        private fun fnv1a(key: String): Int {
            var hash = 0x811C9DC5.toInt()
            for (byte in key.toByteArray(Charsets.UTF_8)) {
                hash = (hash xor (byte.toInt() and 0xFF)) * 0x01000193
            }
            return hash
        }

        private fun hsv(hue: Float, saturation: Float, value: Float): Int {
            val h = ((hue % 360f) + 360f) % 360f / 60f
            val s = saturation.coerceIn(0f, 1f)
            val v = value.coerceIn(0f, 1f)
            val sector = floor(h.toDouble()).toInt()
            val f = h - sector
            val p = v * (1f - s)
            val q = v * (1f - s * f)
            val t = v * (1f - s * (1f - f))
            val (r, g, b) = when (sector % 6) {
                0 -> Triple(v, t, p)
                1 -> Triple(q, v, p)
                2 -> Triple(p, v, t)
                3 -> Triple(p, q, v)
                4 -> Triple(t, p, v)
                else -> Triple(v, p, q)
            }
            return Color.rgb(
                (r * 255f).roundToInt().coerceIn(0, 255),
                (g * 255f).roundToInt().coerceIn(0, 255),
                (b * 255f).roundToInt().coerceIn(0, 255),
            )
        }

        private fun hash2(x: Int, y: Int, seed: Int): Float {
            var h = (seed xor (x * 0x27d4eb2d) xor (y * 0x165667b1))
            h = (h xor (h ushr 15)) * 0x2c1b3c6d
            h = (h xor (h ushr 12)) * 0x297a2d39
            h = h xor (h ushr 15)
            return (h and 0xFFFFFF) / 16777215f
        }

        private fun valueNoise(x: Float, y: Float, seed: Int): Float {
            val xi = floor(x.toDouble()).toInt()
            val yi = floor(y.toDouble()).toInt()
            val xf = x - xi
            val yf = y - yi
            val u = xf * xf * (3f - 2f * xf)
            val v = yf * yf * (3f - 2f * yf)
            val a = hash2(xi, yi, seed)
            val b = hash2(xi + 1, yi, seed)
            val c = hash2(xi, yi + 1, seed)
            val d = hash2(xi + 1, yi + 1, seed)
            val top = a + (b - a) * u
            val bottom = c + (d - c) * u
            return top + (bottom - top) * v
        }

        private fun fbm(x: Float, y: Float, seed: Int, octaves: Int): Float {
            var amplitude = 0.5f
            var frequency = 1f
            var total = 0f
            var norm = 0f
            for (i in 0 until octaves) {
                total += valueNoise(x * frequency, y * frequency, seed + i * 17) * amplitude
                norm += amplitude
                amplitude *= 0.5f
                frequency *= 2.03f
            }
            return total / norm
        }

        private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        private fun buildMask(seed: Int): FloatArray {
            val mask = FloatArray(TEXTURE_SIZE * TEXTURE_SIZE)
            val half = (TEXTURE_SIZE - 1) / 2f
            for (py in 0 until TEXTURE_SIZE) {
                val ny = (py - half) / half
                for (px in 0 until TEXTURE_SIZE) {
                    val nx = (px - half) / half
                    val r = hypot(nx, ny)
                    if (r >= 1f) continue
                    val wx = nx + (fbm(nx * 1.35f + 11.3f, ny * 1.35f - 4.7f, seed, 3) - 0.5f) * 0.9f
                    val wy = ny + (fbm(nx * 1.35f - 7.9f, ny * 1.35f + 15.1f, seed + 29, 3) - 0.5f) * 0.9f
                    val wr = hypot(wx, wy)
                    val body = 1f - smoothstep(0.16f, 0.98f, wr)
                    val tex = smoothstep(0.22f, 0.78f, fbm(nx * 3.1f + 41.7f, ny * 3.1f - 13.2f, seed + 7, 3))
                    val wisp = fbm(nx * 6.8f - 5.1f, ny * 6.8f + 22.4f, seed + 13, 2)
                    var a = body * (0.32f + 0.68f * tex) * (0.52f + 0.48f * wisp)
                    a *= 1f - smoothstep(0.70f, 1.0f, r)
                    mask[py * TEXTURE_SIZE + px] = a
                }
            }
            return mask
        }

        private fun tint(mask: FloatArray, color: Int): Bitmap {
            val size = TEXTURE_SIZE
            val pixels = IntArray(size * size)
            val red = Color.red(color)
            val green = Color.green(color)
            val blue = Color.blue(color)
            for (i in mask.indices) {
                val alpha = (mask[i].coerceIn(0f, 1f) * 255f).roundToInt()
                pixels[i] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        }

    }
}
