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

    String getDescription();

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
