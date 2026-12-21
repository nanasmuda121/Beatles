/** Aplikasi ini dibuat oleh Nanas untuk dikembangkan bersama dan bersifat opensource bersyarat reseller */

/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.models

import com.nanzbeatles.innertube.models.YTItem

data class ItemsPage(
    val items: List<YTItem>,
    val continuation: String?,
)
