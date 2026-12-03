package com.serato.mobile.library

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.serato.mobile.R
import com.serato.mobile.state.DiagnosticLog

data class CrateTrack(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val isVideo: Boolean
)

enum class CrateFilter(val label: String) {
    ALL("ALL"),
    AUDIO("AUDIO"),
    VIDEO("VIDEO"),
    SAVED("CRATE")
}

object CrateLibrary {
    private val savedIds = mutableSetOf<String>()

    fun builtInSamples(context: Context): List<CrateTrack> {
        val pkg = context.packageName
        return listOf(
            CrateTrack(
                id = 1001L,
                uri = "android.resource://$pkg/${R.raw.sample_kick_125bpm}",
                title = "Sample Kick Groove (125 BPM)",
                artist = "Built-In Loop",
                durationMs = 3840L,
                isVideo = false
            ),
            CrateTrack(
                id = 1002L,
                uri = "android.resource://$pkg/${R.raw.sample_acid_bass}",
                title = "Sample Acid Bassline",
                artist = "Built-In Loop",
                durationMs = 3840L,
                isVideo = false
            ),
            CrateTrack(
                id = 1003L,
                uri = "android.resource://$pkg/${R.raw.sample_hat_groove}",
                title = "Sample Hi-Hat Pattern",
                artist = "Built-In Loop",
                durationMs = 3840L,
                isVideo = false
            ),
            CrateTrack(
                id = 1004L,
                uri = "android.resource://$pkg/${R.raw.sample_pad_chord}",
                title = "Sample Stereo Chord Pad",
                artist = "Built-In Loop",
                durationMs = 3840L,
                isVideo = false
            )
        )
    }

    fun toggleSaved(track: CrateTrack) {
        val key = "${track.isVideo}_${track.id}"
        if (!savedIds.add(key)) {
            savedIds.remove(key)
        }
    }

    fun isSaved(track: CrateTrack): Boolean = savedIds.contains("${track.isVideo}_${track.id}")

    fun scanTracks(
        context: Context,
        query: String = "",
        filter: CrateFilter = CrateFilter.ALL
    ): List<CrateTrack> {
        val results = mutableListOf<CrateTrack>()
        val q = query.trim().lowercase()

        if (filter != CrateFilter.VIDEO) {
            for (sample in builtInSamples(context)) {
                val matchesQuery = q.isEmpty() ||
                    sample.title.lowercase().contains(q) ||
                    sample.artist.lowercase().contains(q)
                val matchesCrate = filter != CrateFilter.SAVED || isSaved(sample)
                if (matchesQuery && matchesCrate) {
                    results.add(sample)
                }
            }

            val audioCols = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION
            )
            try {
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    audioCols,
                    null,
                    null,
                    "${MediaStore.Audio.Media.TITLE} ASC"
                )?.use { c ->
                    val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val durIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    while (c.moveToNext() && results.size < 400) {
                        val id = c.getLong(idIdx)
                        val title = c.getString(titleIdx) ?: "Untitled Audio"
                        val artist = c.getString(artistIdx) ?: "Unknown Artist"
                        val item = CrateTrack(
                            id = id,
                            uri = ContentUris.withAppendedId(
                                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                id
                            ).toString(),
                            title = title,
                            artist = artist,
                            durationMs = c.getLong(durIdx).coerceAtLeast(0L),
                            isVideo = false
                        )
                        val matchesQuery = q.isEmpty() || title.lowercase().contains(q) || artist.lowercase().contains(q)
                        val matchesCrate = filter != CrateFilter.SAVED || isSaved(item)
                        if (matchesQuery && matchesCrate) {
                            results.add(item)
                        }
                    }
                }
            } catch (t: Throwable) {
                DiagnosticLog.log("CrateLibrary", "Audio scan error: ${t.message}", isError = true)
            }
        }

        if (filter != CrateFilter.AUDIO) {
            val videoCols = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION
            )
            try {
                context.contentResolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    videoCols,
                    null,
                    null,
                    "${MediaStore.Video.Media.TITLE} ASC"
                )?.use { c ->
                    val idIdx = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val titleIdx = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                    val durIdx = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    while (c.moveToNext() && results.size < 500) {
                        val id = c.getLong(idIdx)
                        val title = c.getString(titleIdx) ?: "Untitled Video"
                        val item = CrateTrack(
                            id = id,
                            uri = ContentUris.withAppendedId(
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                                id
                            ).toString(),
                            title = title,
                            artist = "Video Crate",
                            durationMs = c.getLong(durIdx).coerceAtLeast(0L),
                            isVideo = true
                        )
                        val matchesQuery = q.isEmpty() || title.lowercase().contains(q)
                        val matchesCrate = filter != CrateFilter.SAVED || isSaved(item)
                        if (matchesQuery && matchesCrate) {
                            results.add(item)
                        }
                    }
                }
            } catch (t: Throwable) {
                DiagnosticLog.log("CrateLibrary", "Video scan error: ${t.message}", isError = true)
            }
        }

        return results.sortedBy { it.title.lowercase() }
    }
}
