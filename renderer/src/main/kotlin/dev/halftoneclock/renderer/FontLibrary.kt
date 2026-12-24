package dev.halftoneclock.renderer

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Typeface
import java.util.concurrent.ConcurrentHashMap

/** One bundled font, as the font picker shows it. */
data class FontInfo(
    val id: String,
    val label: String,
    val group: String,
    /** "OFL 1.1" or "Apache 2.0". The full license text is bundled next to the font. */
    val license: String,
    /** A short warning or tip about where the font works best, or null. */
    val hint: String? = null,
    /** Variation settings for variable fonts (the file's default is often the thinnest weight). */
    internal val variation: String? = null,
)

/**
 * The fonts that ship inside the app, as files in the assets folder (fonts/<id>.ttf).
 * No font is ever downloaded, so the app needs no internet access.
 *
 * Call [init] once per process (the app's Application class does) before drawing.
 * A font that cannot be found or loaded is reported as null and the face uses its own default.
 */
object FontLibrary {

    const val DEFAULT_ID = "default"

    const val GROUP_CLEAN = "Clean"
    const val GROUP_ROUNDED = "Rounded"
    const val GROUP_DISPLAY = "Bold and display"
    const val GROUP_TECH = "Tech and mono"
    const val GROUP_SERIF = "Serif"
    const val GROUP_SCRIPT = "Script and brush"

    private const val OFL = "OFL 1.1"
    private const val APACHE = "Apache 2.0"
    private const val THIN_HINT = "Thin strokes: best on Line art, Rings and Flip. On dot faces choose a high resolution, or strokes may break up."
    private const val SCRIPT_HINT = "Script digits vary in width. Looks best on Rings, Line art and large dot faces."
    private const val BRUSH_HINT = "Thick brush strokes work well as dots. Digits are a little uneven on the flip clock."

    val fonts: List<FontInfo> = listOf(
        FontInfo("inter", "Inter", GROUP_CLEAN, OFL, variation = "'wght' 600, 'opsz' 32"),
        FontInfo("poppins", "Poppins", GROUP_CLEAN, OFL),
        FontInfo("montserrat", "Montserrat", GROUP_CLEAN, OFL, variation = "'wght' 700"),
        FontInfo("manrope", "Manrope", GROUP_CLEAN, OFL, variation = "'wght' 700"),
        FontInfo("dmsans", "DM Sans", GROUP_CLEAN, OFL, variation = "'wght' 700, 'opsz' 40"),
        FontInfo("outfit", "Outfit", GROUP_CLEAN, OFL, variation = "'wght' 600"),
        FontInfo("sora", "Sora", GROUP_CLEAN, OFL, variation = "'wght' 600"),
        FontInfo("nunito", "Nunito", GROUP_ROUNDED, OFL, variation = "'wght' 800"),
        FontInfo("quicksand", "Quicksand", GROUP_ROUNDED, OFL, variation = "'wght' 700"),
        FontInfo("comfortaa", "Comfortaa", GROUP_ROUNDED, OFL, variation = "'wght' 700"),
        FontInfo("bebasneue", "Bebas Neue", GROUP_DISPLAY, OFL),
        FontInfo("oswald", "Oswald", GROUP_DISPLAY, OFL, variation = "'wght' 600"),
        FontInfo("anton", "Anton", GROUP_DISPLAY, OFL),
        FontInfo("bungee", "Bungee", GROUP_DISPLAY, OFL),
        FontInfo("unbounded", "Unbounded", GROUP_DISPLAY, OFL, variation = "'wght' 700"),
        FontInfo("righteous", "Righteous", GROUP_DISPLAY, OFL),
        FontInfo("orbitron", "Orbitron", GROUP_TECH, OFL, variation = "'wght' 700"),
        FontInfo("audiowide", "Audiowide", GROUP_TECH, OFL),
        FontInfo("chakrapetch", "Chakra Petch", GROUP_TECH, OFL),
        FontInfo("spacemono", "Space Mono", GROUP_TECH, OFL),
        FontInfo("jetbrainsmono", "JetBrains Mono", GROUP_TECH, OFL, variation = "'wght' 700"),
        FontInfo("playfairdisplay", "Playfair Display", GROUP_SERIF, OFL, variation = "'wght' 700"),
        FontInfo("lora", "Lora", GROUP_SERIF, OFL, variation = "'wght' 600"),
        FontInfo("pacifico", "Pacifico", GROUP_SCRIPT, OFL, BRUSH_HINT),
        FontInfo("kaushanscript", "Kaushan Script", GROUP_SCRIPT, OFL, BRUSH_HINT),
        FontInfo("caveatbrush", "Caveat Brush", GROUP_SCRIPT, OFL, BRUSH_HINT),
        FontInfo("permanentmarker", "Permanent Marker", GROUP_SCRIPT, APACHE, BRUSH_HINT),
        FontInfo("lobster", "Lobster", GROUP_SCRIPT, OFL, BRUSH_HINT),
        FontInfo("dancingscript", "Dancing Script", GROUP_SCRIPT, OFL, SCRIPT_HINT, variation = "'wght' 700"),
        FontInfo("satisfy", "Satisfy", GROUP_SCRIPT, APACHE, SCRIPT_HINT),
        FontInfo("yellowtail", "Yellowtail", GROUP_SCRIPT, APACHE, SCRIPT_HINT),
        FontInfo("sacramento", "Sacramento", GROUP_SCRIPT, OFL, THIN_HINT),
    )

    @Volatile
    private var assets: AssetManager? = null
    private val cache = ConcurrentHashMap<String, Typeface>()
    private val failed = ConcurrentHashMap.newKeySet<String>()

    fun init(context: Context) {
        assets = context.applicationContext.assets
    }

    fun info(id: String): FontInfo? = fonts.firstOrNull { it.id == id }

    /** The font for [id], or null for "default", an unknown id, or a font that failed to load. */
    fun typeface(id: String): Typeface? {
        if (id == DEFAULT_ID) return null
        cache[id]?.let { return it }
        if (id in failed) return null
        val info = info(id) ?: return null
        val loaded = load(info)
        if (loaded == null) {
            failed.add(id)
            return null
        }
        cache[id] = loaded
        return loaded
    }

    /** The font for [id], or [fallback] when it is the default or unavailable. */
    fun typeface(id: String, fallback: Typeface): Typeface = typeface(id) ?: fallback

    /** The license text bundled with a font, or an empty string when it is missing. */
    fun licenseText(id: String): String {
        val am = assets ?: return ""
        if (info(id) == null) return ""
        return try {
            am.open("fonts/licenses/$id.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            ""
        }
    }

    private fun load(info: FontInfo): Typeface? {
        val am = assets ?: return null
        val path = "fonts/${info.id}.ttf"
        return try {
            if (info.variation != null) {
                Typeface.Builder(am, path).setFontVariationSettings(info.variation).build()
                    ?: Typeface.createFromAsset(am, path)
            } else {
                Typeface.createFromAsset(am, path)
            }
        } catch (e: Exception) {
            null
        }
    }
}
