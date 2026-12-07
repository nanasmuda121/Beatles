package com.nanzbeatles.nanas.font

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class FontsourceListItem(
    val id: String = "",
    val family: String = "",
    val subsets: List<String> = emptyList(),
    val weights: List<Int> = emptyList(),
    val styles: List<String> = emptyList(),
    val defSubset: String = "latin",
    val variable: Boolean = false,
    val lastModified: String = "",
    val category: String = "",
    val license: String = "",
    val type: String = "",
    val popularityRank: Int = Int.MAX_VALUE,
)

@Serializable
data class FontsourceUrlBundle(
    val woff2: String? = null,
    val woff: String? = null,
    val ttf: String? = null,
)

@Serializable
data class FontsourceVariantEntry(
    val url: FontsourceUrlBundle? = null,
)

@Serializable
data class FontsourceDetailResponse(
    val id: String = "",
    val family: String = "",
    val subsets: List<String> = emptyList(),
    val weights: List<Int> = emptyList(),
    val styles: List<String> = emptyList(),
    val defSubset: String = "latin",
    val variable: Boolean = false,
    val lastModified: String = "",
    val category: String = "",
    val license: String = "",
    val type: String = "",
    val version: String? = null,
    val npmVersion: String? = null,
    val source: String? = null,
    val author: String? = null,
    val authors: List<String> = emptyList(),
    val variants: Map<String, Map<String, Map<String, FontsourceVariantEntry>>> = emptyMap(),
) {
    fun resolvedAuthorText(): String? {
        val cleaned = buildList {
            author?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            authors.map { it.trim() }.filter { it.isNotEmpty() }.forEach(::add)
        }.distinct()
        return if (cleaned.isEmpty()) null else cleaned.joinToString(", ")
    }
}

@Serializable
data class GoogleFontsListResponse(
    val items: List<GoogleFontItem> = emptyList(),
)

@Serializable
data class GoogleFontItem(
    val family: String = "",
    val category: String = "",
    val subsets: List<String> = emptyList(),
    val variants: List<String> = emptyList(),
    val files: Map<String, String> = emptyMap(),
    val lastModified: String = "",
)

data class SelectedTtfVariant(
    val weight: Int,
    val style: String,
    val subset: String,
    val ttfUrl: String,
    val targetFileName: String,
)

enum class FontRole(
    val labelId: String,
    val labelEn: String,
) {
    APP_UI("Font UI Aplikasi", "App UI Font"),
    DISPLAY("Font Judul / Display", "Display / Heading Font"),
    LYRICS("Font Lirik", "Lyrics Font"),
    EXPORTER("Font Poster & Video Lirik", "Poster & Lyric Video Font"),
}

enum class BuiltInFontOption(
    val prefValue: String,
    val displayNameId: String,
    val displayNameEn: String,
) {
    DEFAULT("DEFAULT", "Bawaan Sistem", "System Default"),
    OUTFIT("OUTFIT", "Outfit (Bawaan)", "Outfit (Built-in)"),
    MANROPE("MANROPE", "Manrope (Bawaan)", "Manrope (Built-in)"),
    SPACE_GROTESK("SPACE_GROTESK", "Space Grotesk (Bawaan)", "Space Grotesk (Built-in)"),
    ;

    companion object {
        fun fromPrefValue(value: String?): BuiltInFontOption? = when (value?.uppercase(Locale.US)) {
            null, "", "DEFAULT", "SYSTEM_DEFAULT" -> DEFAULT
            "OUTFIT", "POPPINS", "ROBOTO", "INTER" -> OUTFIT
            "MANROPE" -> MANROPE
            "SPACE_GROTESK" -> SPACE_GROTESK
            else -> null
        }

        fun isBuiltIn(value: String?): Boolean = fromPrefValue(value) != null
    }
}

@Serializable
data class DownloadedFontVariantRecord(
    val weight: Int = 400,
    val style: String = "normal",
    val subset: String = "latin",
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val isVariable: Boolean = false,
)

@Serializable
data class DownloadedFontMetadata(
    val id: String = "",
    val family: String = "",
    val category: String = "sans-serif",
    val license: String = "",
    val sourceUrl: String? = null,
    val author: String? = null,
    val subsets: List<String> = listOf("latin"),
    val weights: List<Int> = listOf(400),
    val styles: List<String> = listOf("normal"),
    val isVariable: Boolean = false,
    val isImported: Boolean = false,
    val installedAtMs: Long = 0L,
    val totalSizeBytes: Long = 0L,
    val variants: List<DownloadedFontVariantRecord> = emptyList(),
)

@Serializable
data class FontBackupReference(
    val id: String = "",
    val family: String = "",
    val weights: List<Int> = listOf(400, 500, 700),
    val includeItalic: Boolean = false,
    val subsets: List<String> = listOf("latin"),
    val isImported: Boolean = false,
    val totalSizeBytes: Long = 0L,
)

@Serializable
data class FontBackupPayload(
    val uiFontId: String = BuiltInFontOption.DEFAULT.prefValue,
    val displayFontId: String = BuiltInFontOption.DEFAULT.prefValue,
    val lyricsFontId: String = BuiltInFontOption.DEFAULT.prefValue,
    val exporterFontId: String = BuiltInFontOption.DEFAULT.prefValue,
    val fontScale: Float = 1f,
    val fontBoldness: Float = 0f,
    val lyricsLineSpacing: Float = 1.3f,
    val referencedFonts: List<FontBackupReference> = emptyList(),
)

enum class FontSortOrder(
    val labelId: String,
    val labelEn: String,
) {
    ALPHABETICAL("A - Z", "A - Z"),
    NEWEST("Terbaru", "Newest"),
    POPULAR("Populer", "Popular"),
}

enum class FontDownloadErrorKind {
    OFFLINE,
    TIMEOUT,
    RATE_LIMITED,
    CLIENT_ERROR,
    SERVER_ERROR,
    CORRUPT_FILE,
    IO_ERROR,
    CANCELLED,
}

sealed interface FontDownloadState {
    data object Idle : FontDownloadState
    data class Running(
        val fontId: String,
        val family: String,
        val progress: Float,
        val downloadedFiles: Int,
        val totalFiles: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : FontDownloadState

    data class Succeeded(
        val fontId: String,
        val family: String,
    ) : FontDownloadState

    data class Failed(
        val fontId: String,
        val family: String,
        val kind: FontDownloadErrorKind,
        val message: String,
    ) : FontDownloadState
}

object FontsourceParser {
    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }

    fun parseList(rawJson: String): List<FontsourceListItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<FontsourceListItem>>(rawJson)
                .filter { it.id.isNotBlank() && it.family.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun parseDetail(rawJson: String): FontsourceDetailResponse? {
        if (rawJson.isBlank()) return null
        return runCatching {
            json.decodeFromString<FontsourceDetailResponse>(rawJson)
                .takeIf { it.id.isNotBlank() && it.family.isNotBlank() }
        }.getOrNull()
    }

    fun parseGoogleFontsList(rawJson: String): List<GoogleFontItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<GoogleFontsListResponse>(rawJson)
                .items
                .filter { it.family.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun sanitizeFontId(rawId: String): String {
        val cleaned = rawId.trim().lowercase(Locale.US)
            .replace(Regex("[^a-z0-9._-]"), "-")
            .trim('-', '.')
        return cleaned.ifEmpty { "custom-font" }
    }

    fun buildVariantFileName(
        subset: String,
        weight: Int,
        style: String,
        extension: String = "ttf",
    ): String {
        val safeSubset = subset.trim().lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_-]"), "-")
            .ifEmpty { "latin" }
        val safeStyle = style.trim().lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_-]"), "")
            .ifEmpty { "normal" }
        val safeExt = extension.trim().lowercase(Locale.US)
            .removePrefix(".")
            .takeIf { it in setOf("ttf", "otf", "ttc") }
            ?: "ttf"
        return "$safeSubset-${weight.coerceIn(100, 1000)}-$safeStyle.$safeExt"
    }

    fun selectTtfVariants(
        detail: FontsourceDetailResponse,
        requestedWeights: List<Int> = listOf(400, 500, 700),
        includeItalic: Boolean = false,
        requestedSubsets: List<String> = listOf("latin"),
    ): List<SelectedTtfVariant> {
        if (detail.variants.isEmpty()) return emptyList()

        val availableWeights = detail.variants.keys.mapNotNull { it.toIntOrNull() }.sorted()
        val targetWeights = requestedWeights
            .ifEmpty { listOf(400) }
            .mapNotNull { req ->
                if (detail.variants.containsKey(req.toString())) {
                    req
                } else {
                    // Closest available weight if exact requested weight isn't present
                    availableWeights.minByOrNull { kotlin.math.abs(it - req) }
                }
            }
            .distinct()
            .ifEmpty { availableWeights.take(1) }

        val targetStyles = buildList {
            add("normal")
            if (includeItalic && detail.styles.any { it.equals("italic", ignoreCase = true) }) {
                add("italic")
            }
        }

        val targetSubsets = requestedSubsets
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(detail.defSubset.ifBlank { "latin" }) }

        val selected = LinkedHashMap<String, SelectedTtfVariant>()

        for (weight in targetWeights) {
            val styleMap = detail.variants[weight.toString()] ?: continue
            for (style in targetStyles) {
                val subsetMap = styleMap[style]
                    ?: if (style == "normal") styleMap.values.firstOrNull() else null
                if (subsetMap == null) continue

                for (subset in targetSubsets) {
                    val directEntry = subsetMap[subset]
                    val chosenSubset: String
                    val chosenUrl: String?
                    if (isUsableTtfUrl(directEntry?.url?.ttf)) {
                        chosenSubset = subset
                        chosenUrl = directEntry?.url?.ttf
                    } else {
                        val fallbackSubset = detail.defSubset.takeIf { isUsableTtfUrl(subsetMap[it]?.url?.ttf) }
                            ?: "latin".takeIf { isUsableTtfUrl(subsetMap[it]?.url?.ttf) }
                            ?: subsetMap.entries.firstOrNull { isUsableTtfUrl(it.value.url?.ttf) }?.key
                        if (fallbackSubset == null) continue
                        chosenSubset = fallbackSubset
                        chosenUrl = subsetMap[fallbackSubset]?.url?.ttf
                    }
                    if (!chosenUrl.isNullOrBlank()) {
                        val fileName = buildVariantFileName(chosenSubset, weight, style, "ttf")
                        selected.putIfAbsent(
                            fileName,
                            SelectedTtfVariant(
                                weight = weight,
                                style = style,
                                subset = chosenSubset,
                                ttfUrl = chosenUrl,
                                targetFileName = fileName,
                            ),
                        )
                    }
                }
            }
        }

        // Last resort fallback: if requested weights/subsets matched nothing, take first valid TTF variant
        if (selected.isEmpty()) {
            val fallbackWeight = detail.variants.keys.mapNotNull { it.toIntOrNull() }
                .minByOrNull { kotlin.math.abs(it - 400) }
                ?: return emptyList()
            val styleMap = detail.variants[fallbackWeight.toString()] ?: return emptyList()
            val (styleKey, subsetMap) = styleMap.entries.firstOrNull { it.key == "normal" }
                ?: styleMap.entries.firstOrNull()
                ?: return emptyList()
            val fallbackSub = detail.defSubset.takeIf { isUsableTtfUrl(subsetMap[it]?.url?.ttf) }
                ?: subsetMap.entries.firstOrNull { isUsableTtfUrl(it.value.url?.ttf) }?.key
                ?: return emptyList()
            val ttfUrl = subsetMap[fallbackSub]?.url?.ttf ?: return emptyList()
            val fileName = buildVariantFileName(fallbackSub, fallbackWeight, styleKey, "ttf")
            selected[fileName] = SelectedTtfVariant(
                weight = fallbackWeight,
                style = styleKey,
                subset = fallbackSub,
                ttfUrl = ttfUrl,
                targetFileName = fileName,
            )
        }

        return selected.values.toList()
    }

    fun selectPreviewTtfVariant(detail: FontsourceDetailResponse): SelectedTtfVariant? {
        val preferredSubsets = listOfNotNull(
            "latin",
            detail.defSubset.takeIf { it.isNotBlank() && it != "latin" },
        )
        val picked = selectTtfVariants(
            detail = detail,
            requestedWeights = listOf(400),
            includeItalic = false,
            requestedSubsets = preferredSubsets.take(1),
        )
        return picked.firstOrNull()
    }

    private fun isUsableTtfUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val normalized = url.substringBefore('?').lowercase(Locale.US)
        return normalized.endsWith(".ttf")
    }
}
