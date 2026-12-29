package dev.tobi.buechertisch.data

import android.graphics.Bitmap
import java.io.File
import java.util.Base64
import java.util.UUID
import kotlin.math.roundToInt

private const val MAX_SIDE = 900
private val ownCover = Regex("covers/[A-Za-z0-9-]+\\.jpg")

/** True if [Item.coverUrl] names a picture taken or chosen by the user instead of a web address. */
fun isOwnCover(url: String?) = url != null && ownCover.matches(url)

/**
 * The user's own cover pictures, kept as small files in [root]/covers and referenced by
 * [Item.coverUrl] as "covers/….jpg". Kept small so that they fit into Android's 25 MB backup.
 */
class CoverStore(private val root: File) {
    fun save(bitmap: Bitmap): String {
        val scale = MAX_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height)
        val small = if (scale >= 1) bitmap
        else Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).roundToInt().coerceAtLeast(1), (bitmap.height * scale).roundToInt().coerceAtLeast(1), true)
        val name = "covers/${UUID.randomUUID()}.jpg"
        file(name).outputStream().use { check(small.compress(Bitmap.CompressFormat.JPEG, 82, it)) }
        return name
    }

    /** The pictures used by [items] as Base64, for the backup file. */
    fun export(items: List<Item>): Map<String, String> = items.mapNotNull { it.coverUrl }.filter(::isOwnCover)
        .filter { file(it).exists() }.associateWith { Base64.getEncoder().encodeToString(file(it).readBytes()) }

    fun import(photos: Map<String, String>) = photos.forEach { (name, data) ->
        // Names come from a file, so never let them point outside our folder
        if (isOwnCover(name)) file(name).writeBytes(Base64.getDecoder().decode(data))
    }

    /** Deletes pictures no book uses. Recent ones stay, they may belong to a book not saved yet. */
    fun clean(items: List<Item>, now: Long = System.currentTimeMillis()) {
        val used = items.mapNotNull { it.coverUrl }.toSet()
        File(root, "covers").listFiles().orEmpty()
            .filter { "covers/${it.name}" !in used && now - it.lastModified() > 24 * 60 * 60 * 1000L }
            .forEach { it.delete() }
    }

    private fun file(name: String) = File(root, name).also { it.parentFile?.mkdirs() }
}
