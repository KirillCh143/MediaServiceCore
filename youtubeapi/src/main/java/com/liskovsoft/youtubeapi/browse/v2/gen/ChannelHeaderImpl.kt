package com.liskovsoft.youtubeapi.browse.v2.gen

import com.liskovsoft.mediaserviceinterfaces.data.ChannelHeader
import com.liskovsoft.youtubeapi.common.models.gen.ThumbnailItem
import com.liskovsoft.youtubeapi.common.models.gen.getHighResThumbnailUrl
import com.liskovsoft.youtubeapi.common.models.gen.getText
import com.liskovsoft.youtubeapi.common.models.gen.getUrl

internal data class ChannelHeaderImpl(
    private val channelId: String?,
    private val title: String?,
    private val subtitle: String?,
    private val description: String?,
    private val fullDescription: String?,
    private val moreInfoTitle: String?,
    private val moreInfo: List<String>?,
    private val avatarUrl: String?,
    private val bannerUrl: String?,
    private val subscribed: Boolean,
    private val subscribeText: String?,
    private val subscribedText: String?
) : ChannelHeader {
    override fun getChannelId(): String? = channelId
    override fun getTitle(): String? = title
    override fun getSubtitle(): String? = subtitle
    override fun getDescription(): String? = description
    override fun getFullDescription(): String? = fullDescription
    override fun getMoreInfoTitle(): String? = moreInfoTitle
    override fun getMoreInfo(): List<String>? = moreInfo
    override fun getAvatarUrl(): String? = avatarUrl
    override fun getBannerUrl(): String? = bannerUrl
    override fun isSubscribed(): Boolean = subscribed
    override fun getSubscribeText(): String? = subscribeText
    override fun getSubscribedText(): String? = subscribedText
}

internal fun ChannelHeaderRenderer.toChannelHeader(channelId: String?): ChannelHeader {
    val subscribeButton = buttons?.firstNotNullOfOrNull { it?.subscribeButtonRenderer }
    val subtitleText = subtitle?.lineRenderer?.items
        ?.mapNotNull { it?.lineItemRenderer?.text?.getText()?.trim() }
        ?.filter { it.isNotEmpty() && it != "•" }
        ?.joinToString(" • ")

    // NOTE: not the compact description: without a description it is a stub like "More about this channel"
    val about = selectableDescription?.selectableTextRenderer?.onSelectCommand?.showEngagementPanelEndpoint
        ?.engagementPanel?.engagementPanelSectionListRenderer?.content?.aboutChannelViewModel
    val description = about?.description

    return ChannelHeaderImpl(
        subscribeButton?.channelId ?: channelId,
        title?.getText(),
        subtitleText?.ifEmpty { null },
        description?.replace(Regex("\\s*\\n\\s*"), " ")?.trim()?.ifEmpty { null }, // one paragraph
        description?.trim()?.ifEmpty { null },
        about?.additionalInfoLabel?.getText(),
        about?.infoRows?.mapNotNull { it?.label?.trim()?.ifEmpty { null } }?.ifEmpty { null },
        avatar?.getHighResThumbnailUrl(),
        backgroundImage?.getBannerUrl(),
        subscribeButton?.subscribed ?: false,
        subscribeButton?.unsubscribedButtonText?.getText(),
        subscribeButton?.subscribedButtonText?.getText()
    )
}

/**
 * A channel without a banner gets this grey pattern on TV
 */
private const val DEFAULT_BANNER_ID = "eIGkzoVKMU1QF5GlDpcnABQ4XCr1BtHt8G8IZMBJrQai4ArttlLxZwZ0_8BEduewwTKRA-VybA"

/**
 * The 1920 px wide picture (the biggest is too heavy for a TV). Null for the default banner.
 */
private fun ThumbnailItem.getBannerUrl(): String? {
    val all = (thumbnails ?: sources)?.filterNotNull() ?: return null
    val best = all.lastOrNull { (it.width?.toIntOrNull() ?: 0) in 1..1920 } ?: all.lastOrNull()
    val url = best?.getUrl()
    return if (url?.contains(DEFAULT_BANNER_ID) == true) null else url
}
