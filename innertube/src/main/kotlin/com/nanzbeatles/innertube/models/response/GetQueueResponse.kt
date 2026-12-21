/** Aplikasi ini dibuat oleh Nanas untuk dikembangkan bersama dan bersifat opensource bersyarat reseller */
package com.nanzbeatles.innertube.models.response

import com.nanzbeatles.innertube.models.PlaylistPanelRenderer
import kotlinx.serialization.Serializable

@Serializable
data class GetQueueResponse(
    val queueDatas: List<QueueData>,
) {
    @Serializable
    data class QueueData(
        val content: PlaylistPanelRenderer.Content,
    )
}
