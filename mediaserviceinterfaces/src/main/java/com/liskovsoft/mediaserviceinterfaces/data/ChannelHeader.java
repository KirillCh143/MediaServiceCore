package com.liskovsoft.mediaserviceinterfaces.data;

/**
 * Info about a channel shown above its videos: banner, avatar, title, subtitle, description, subscription.
 */
public interface ChannelHeader {
    String getChannelId();

    String getTitle();

    /**
     * Localized text, e.g. "@handle • 185K subscribers"
     */
    String getSubtitle();

    /**
     * The description as one paragraph (for a short preview)
     */
    String getDescription();

    /**
     * The whole description with its line breaks (the About panel)
     */
    String getFullDescription();

    /**
     * Localized title of the info rows, e.g. "More info"
     */
    String getMoreInfoTitle();

    /**
     * Localized info rows of the About panel: country, joined date, subscribers, videos, views
     */
    java.util.List<String> getMoreInfo();

    String getAvatarUrl();

    /**
     * The channel banner. Usually a 16:9 picture (the web shows its central strip). Null when the channel has no banner.
     */
    String getBannerUrl();

    boolean isSubscribed();

    /**
     * Localized text of the button when not subscribed, e.g. "Subscribe"
     */
    String getSubscribeText();

    /**
     * Localized text of the button when subscribed, e.g. "Subscribed"
     */
    String getSubscribedText();
}
