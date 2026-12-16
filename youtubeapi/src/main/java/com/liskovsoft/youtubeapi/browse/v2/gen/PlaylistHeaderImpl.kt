package com.liskovsoft.youtubeapi.browse.v2.gen

import com.liskovsoft.mediaserviceinterfaces.data.PlaylistHeader
import com.liskovsoft.youtubeapi.common.models.gen.TextItem
import com.liskovsoft.youtubeapi.common.models.gen.getText

internal data class PlaylistHeaderImpl(
    private val title: String?,
    private val privacy: Int,
    private val owner: String?,
    private val videoCount: String?
) : PlaylistHeader {
    override fun getTitle(): String? = title
    override fun getPrivacy(): Int = privacy
    override fun getOwner(): String? = owner
    override fun getVideoCount(): String? = videoCount
}

/**
 * Bylines of a TV playlist page: [privacy badge] [owner] [N videos] [views], separated by "   " or "•" items.
 */
internal fun TwoColumnRenderer.LeftColumn.EntityMetadataRenderer.toPlaylistHeader(): PlaylistHeader {
    var privacy = PlaylistHeader.PRIVACY_UNKNOWN
    val texts = mutableListOf<TextItem>()

    bylines?.forEach { byline ->
        byline?.lineRenderer?.items?.forEach { item ->
            val renderer = item?.lineItemRenderer
            when (renderer?.badge?.metadataBadgeRenderer?.icon?.iconType) {
                "PRIVACY_PUBLIC" -> privacy = PlaylistHeader.PRIVACY_PUBLIC
                "PRIVACY_UNLISTED" -> privacy = PlaylistHeader.PRIVACY_UNLISTED
                "PRIVACY_PRIVATE", "LOCK" -> privacy = PlaylistHeader.PRIVACY_PRIVATE
            }
            renderer?.text?.let { if (!isSeparator(it)) texts.add(it) }
        }
    }

    // The count is the "number + label" item (two runs), e.g. "182" + " videos"
    val countIndex = texts.indexOfFirst { it.runs?.size == 2 && it.runs[0]?.text?.trim()?.firstOrNull()?.isDigit() == true }
    val owner = if (countIndex > 0) texts[0].getText()?.trim() else null

    return PlaylistHeaderImpl(
        title?.getText(),
        privacy,
        owner,
        if (countIndex >= 0) texts[countIndex].getText()?.trim() else null
    )
}

private fun isSeparator(text: TextItem): Boolean = text.getText()?.trim().let { it.isNullOrEmpty() || it == "•" }
