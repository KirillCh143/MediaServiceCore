package com.liskovsoft.youtubeapi.browse.v2.gen

import com.liskovsoft.youtubeapi.common.models.gen.*
import com.liskovsoft.youtubeapi.next.v2.gen.ContinuationItem
import com.liskovsoft.youtubeapi.next.v2.gen.ShelfRenderer

internal data class SectionWrapper(
    val itemSectionRenderer: ShelfListWrapper?,
    val richItemRenderer: RichItemRenderer?,
    val richSectionRenderer: RichSectionRenderer?,
    val continuationItemRenderer: ContinuationItemRenderer?,
    val gridVideoRenderer: VideoItem?, // Topic channel e.g. 'tanki - topic'
    val playlistVideoRenderer: VideoItem?, // ChannelPlaylist
    val gridPlaylistRenderer: PlaylistItem?, // ChannelPlaylist continuation
    val gridRenderer: GridRenderer?,
    val musicResponsiveHeaderRenderer: RadioItem?
)

internal data class TabRenderer(
    val title: String?,
    val content: Content?,
    val endpoint: NavigationEndpointItem?,
    val thumbnail: ThumbnailItem?,
    val presentationStyle: PresentationStyle?
) {
    data class Content(
        val sectionListRenderer: SectionListRenderer?,
        val richGridRenderer: RichGridRenderer?,
        val tvSurfaceContentRenderer: TvSurfaceContentRenderer?
    )
    data class PresentationStyle(
        val style: String?
    )
}

internal data class SectionListRenderer(
    val contents: List<SectionWrapper?>?
)

internal data class RichGridRenderer(
    val contents: List<SectionWrapper?>?,
    val header: Header?
) {
    data class Header(
        val feedFilterChipBarRenderer: FeedFilterChipBarRenderer?,
        val chipBarViewModel: ChipBarViewModel?
    )
}

internal data class FeedFilterChipBarRenderer(
    val contents: List<ChipItemWrapper?>?
)

internal data class ChipBarViewModel(
    val chips: List<ChipItemWrapper?>?
)

internal data class ChipItemWrapper(
    val chipCloudChipRenderer: ChipCloudChipRenderer?,
    val chipViewModel: ChipViewModel?,
    val listItemViewModel: ListItemViewModel?
)

// WhatToWatch only
internal data class RichSectionRenderer(
    val content: Content?
) {
    data class Content(
        val richShelfRenderer: RichShelfRenderer?
    ) {
        data class RichShelfRenderer(
            val title: TextItem?,
            val contents: List<Content?>?
        ) {
            data class Content(
                val richItemRenderer: RichItemRenderer?,
                val continuationItemRenderer: ContinuationItemRenderer?
            )
        }
    }
}

internal data class TvSurfaceContentRenderer(
    val content: Content?,
    val continuation: ContinuationItem?,
    val header: Header?
) {
    data class Content(
        val sectionListRenderer: ShelfListWrapper?,
        val gridRenderer: GridRenderer?, // TV
        val twoColumnRenderer: TwoColumnRenderer? // TV
    )
    data class Header(
        val channelHeaderRenderer: ChannelHeaderRenderer? // TV channel page
    )
}

/**
 * Top of the TV channel page: banner (backgroundImage), avatar, title, "@handle • N subscribers", buttons, description
 */
internal data class ChannelHeaderRenderer(
    val backgroundImage: ThumbnailItem?,
    val avatar: ThumbnailItem?,
    val title: TextItem?,
    val subtitle: TwoColumnRenderer.LeftColumn.EntityMetadataRenderer.Byline?,
    val buttons: List<Button?>?,
    val selectableDescription: SelectableDescription?
) {
    data class Button(
        val subscribeButtonRenderer: SubscribeButton?
    ) {
        data class SubscribeButton(
            val subscribed: Boolean?,
            val channelId: String?,
            val subscribedButtonText: TextItem?,
            val unsubscribedButtonText: TextItem?
        )
    }
    data class SelectableDescription(
        val selectableTextRenderer: SelectableTextRenderer?
    ) {
        data class SelectableTextRenderer(
            val compactDescription: TextItem?,
            val onSelectCommand: OnSelectCommand?
        ) {
            data class OnSelectCommand(
                val showEngagementPanelEndpoint: ShowEngagementPanelEndpoint?
            ) {
                data class ShowEngagementPanelEndpoint(
                    val engagementPanel: EngagementPanel?
                ) {
                    data class EngagementPanel(
                        val engagementPanelSectionListRenderer: PanelRenderer?
                    ) {
                        data class PanelRenderer(
                            val content: PanelContent?
                        ) {
                            data class PanelContent(
                                val aboutChannelViewModel: AboutChannelViewModel?
                            ) {
                                data class AboutChannelViewModel(
                                    val description: String?,
                                    val additionalInfoLabel: TextItem?,
                                    val infoRows: List<InfoRow?>?
                                ) {
                                    data class InfoRow(
                                        val label: String?
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class TwoColumnRenderer(
    val leftColumn: LeftColumn?,
    val rightColumn: RightColumn?
) {
    data class LeftColumn(
        val entityMetadataRenderer: EntityMetadataRenderer?
    ) {
        data class EntityMetadataRenderer(
            val title: TextItem?,
            val bylines: List<Byline?>?
        ) {
            data class Byline(
                val lineRenderer: LineRenderer?
            ) {
                data class LineRenderer(
                    val items: List<Item?>?
                ) {
                    data class Item(
                        val lineItemRenderer: LineItemRenderer?
                    ) {
                        data class LineItemRenderer(
                            val text: TextItem?,
                            val badge: Badge?
                        ) {
                            data class Badge(
                                val metadataBadgeRenderer: MetadataBadgeRenderer?
                            ) {
                                data class MetadataBadgeRenderer(
                                    val icon: IconItem?
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    data class RightColumn(
        val playlistVideoListRenderer: PlaylistVideoListRenderer?
    )
}

internal data class TvSecondaryNavRenderer(
    val sections: List<Section?>?
) {
    data class Section(
        val tvSecondaryNavSectionRenderer: TvSecondaryNavSectionRenderer?
    ) {
        data class TvSecondaryNavSectionRenderer(
            val tabs: List<Tab>
        )
    }
}

// Subscriptions, Sports
internal data class ShelfListWrapper(
    val contents: List<Shelf?>?,
    val continuations: List<ContinuationItem?>?
)

// Common item (WhatToWatch, Subscriptions)
internal data class RichItemRenderer(
    val content: ItemWrapper?
)

// Common item (WhatToWatch, Subscriptions)
internal data class ContinuationItemRenderer(
    val continuationEndpoint: NavigationEndpoint?
)

internal data class ContinuationCommand(
    val token: String?
)

internal data class ChipCloudChipRenderer(
    val text: TextItem?,
    val content: Content?,
    val navigationEndpoint: NavigationEndpoint? // possible duplicate?
)

internal data class ChipViewModel(
    val text: String?,
    val displayType: String?,
    val tapCommand: OnTap?
)

internal data class ListItemViewModel(
    val title: TextItem?,
    val rendererContext: RendererContext?
)

internal data class NavigationEndpoint(
    val continuationCommand: ContinuationCommand?
)

/////

internal data class GuideItem(
    val thumbnail: ThumbnailItem?,
    val formattedTitle: TextItem?,
    val navigationEndpoint: NavigationEndpointItem?,
    val badges: Badges?,
    val presentationStyle: String?
) {
    data class Badges(
        val liveBroadcasting: Boolean?
    )
}

// Kids only
internal data class AnchoredSectionRenderer(
    val title: String?,
    val navigationEndpoint: NavigationEndpointItem?,
    val content: ContentItem?
) {
    data class ContentItem(
        val sectionListRenderer: SectionListRenderer?
    ) {
        data class SectionListRenderer(
            val contents: List<ContentItem?>?
        ) {
            data class ContentItem(
                val itemSectionRenderer: ItemSectionRenderer?
            ) {
                data class ItemSectionRenderer(
                    val contents: List<ItemWrapper?>?
                )
            }
        }
    }
}

// Reel only. Basic data. No title or description.
internal data class ReelWatchEndpoint(
    val videoId: String?,
    val playerParams: String?,
    val params: String?,
    val thumbnail: ThumbnailItem?,
    val overlay: Overlay?
) {
    data class Overlay(
        val reelPlayerOverlayRenderer: ReelPlayerOverlayRenderer?
    )
}

// Reel only. Extended data.
internal data class ReelPlayerHeaderRenderer(
    val reelTitleText: TextItem?,
    val channelTitleText: TextItem?,
    val timestampText: TextItem?,
    val channelNavigationEndpoint: NavigationEndpointItem?,
    val channelThumbnail: ThumbnailItem?,
    val reelTitleOnClickCommand: NavigationEndpointItem?
)

// Corresponds to the row
internal data class Shelf(
    val shelfRenderer: ShelfRenderer?,
    val channelFeaturedContentRenderer: ChannelFeaturedContentRenderer?,
    val playlistVideoListRenderer: PlaylistVideoListRenderer?,
    val gridRenderer: GridRenderer?,
    val videoRenderer: VideoItem?,
    val playlistRenderer: PlaylistItem?
)

internal data class PlaylistVideoListRenderer(
    val contents: List<ItemWrapper?>?,
    val continuations: List<ContinuationItem?>?
)

internal data class GridRenderer(
    val items: List<ItemWrapper?>?,
    val continuations: List<ContinuationItem?>?,
    val showMoreText: TextItem?,
    val showFewerText: TextItem?
)

internal data class Content(
    val horizontalListRenderer: HorizontalListRenderer?,
    val sectionListRenderer: SectionListRenderer?
) {
    data class HorizontalListRenderer(
        val items: List<ItemWrapper?>?,
        val continuations: List<ContinuationItem?>?
    )

    data class SectionListRenderer(
        val contents: List<Shelf?>?
    ) {
        data class Shelf(
            val shelfRenderer: ShelfRenderer?
        )
    }
}

internal data class ChannelFeaturedContentRenderer(
    val items: List<ItemWrapper?>?
)