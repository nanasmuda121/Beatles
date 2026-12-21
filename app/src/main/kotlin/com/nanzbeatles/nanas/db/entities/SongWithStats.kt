/** Aplikasi ini dibuat oleh Nanas untuk dikembangkan bersama dan bersifat opensource bersyarat reseller */

/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.db.entities

import androidx.compose.runtime.Immutable

@Immutable
data class SongWithStats(
    val id: String,
    val title: String,
    val artistName: String?,
    val thumbnailUrl: String,
    val songCountListened: Int,
    val timeListened: Long?,
    val isVideo: Boolean = false,
)
