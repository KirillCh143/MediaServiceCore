package com.liskovsoft.mediaserviceinterfaces.data;

/**
 * Info about a playlist shown above its videos: title, privacy, owner, number of videos.
 */
public interface PlaylistHeader {
    int PRIVACY_UNKNOWN = -1;
    int PRIVACY_PUBLIC = 0;
    int PRIVACY_UNLISTED = 1;
    int PRIVACY_PRIVATE = 2;

    String getTitle();

    /**
     * One of the PRIVACY_* constants
     */
    int getPrivacy();

    /**
     * Name of the owner channel. Null for auto-generated playlists.
     */
    String getOwner();

    /**
     * Localized text, e.g. "44 videos"
     */
    String getVideoCount();
}
