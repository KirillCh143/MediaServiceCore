package com.liskovsoft.youtubeapi.service.internal

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.app.AppService
import com.liskovsoft.youtubeapi.app.PoTokenGate
import com.liskovsoft.youtubeapi.app.ReloadPlaybackGate
import com.liskovsoft.youtubeapi.common.helpers.AppClient
import com.liskovsoft.youtubeapi.innertube.InnertubeService
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItemFormatInfo
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService

internal object FormatInfoWrapper {
    private enum class ProviderType { INNERTUBE, LEGACY }

    /**
     * MOD: the format info and the playback nonce of its /player fetch. The nonce is reset before each fetch, so it's kept
     * per video: the history of the playing video goes with its own nonce even after the next video is fetched in advance.
     */
    private class Entry(val formatInfo: MediaItemFormatInfo, val cpn: String?)

    // MOD: the played videos, the current and the previous one (its last history update may come after the next video's load)
    private const val PLAYBACK_CACHE_SIZE = 2
    private val mPlaybackEntries = LinkedHashMap<String, Entry>()
    // MOD: the videos fetched in advance (the next video, a focused card): become played ones on their getFormatInfo
    private const val PREFETCH_CACHE_SIZE = 2
    private val mPrefetchedEntries = LinkedHashMap<String, Entry>()
    // MOD: guards the cache only (never held during a fetch, unlike the lock)
    private val cacheLock = Any()
    private val mInnertubeProvider: (AppClient, String, String?) -> MediaItemFormatInfo? =
        { client, videoId, clickTrackingParams -> getFormatInfoInnertube(client, videoId, clickTrackingParams) }
    private val mLegacyProvider: (AppClient, String, String?) -> MediaItemFormatInfo? =
        { client, videoId, clickTrackingParams -> getFormatInfoLegacy(client, videoId, clickTrackingParams) }
    private val lock = Any()
    private val CLIENT_LIST = arrayOf(
        Pair(AppClient.TV, ProviderType.LEGACY), // Supports auth. Fixes "please sign in" bug! (the best for Premium users)
        Pair(AppClient.TV_SAMSUNG, ProviderType.LEGACY), // Supports auth. Still contains DASH formats
        Pair(AppClient.TV_DOWNGRADED, ProviderType.LEGACY), // works with old UAs like old Cobalt and old Xbox (non-tcl players)
        Pair(AppClient.WEB, ProviderType.INNERTUBE), // Fix video clip blocked in current location
        Pair(AppClient.WEB_EMBED, ProviderType.LEGACY), // Restricted (18+) videos (not working)
        //AppClient.ANDROID_REEL, // doesn't require pot and cipher (hangs on all engines)
        Pair(AppClient.WEB_SAFARI, ProviderType.LEGACY),
        Pair(AppClient.IOS, ProviderType.LEGACY),
        Pair(AppClient.GEO, ProviderType.LEGACY), // Fix video clip blocked in current location
        Pair(AppClient.MWEB, ProviderType.LEGACY), // single audio language
        //AppClient.TV_LEGACY,
        //AppClient.TV_EMBED, // single audio language
        Pair(AppClient.ANDROID_VR, ProviderType.LEGACY), // doesn't require pot and cipher (often hangs?)
        //AppClient.TV_SIMPLY, // hangs?
        //AppClient.ANDROID_SDK_LESS, // doesn't require pot (hangs on Cronet!)
    )
    private var mActualClient: Pair<AppClient, ProviderType>? = null
    private var mNextClient: Pair<AppClient, ProviderType>? = null
    private var mIsUnplayable: Boolean = false

    @JvmStatic
    fun getFormatInfo(videoId: String?, clickTrackingParams: String?): MediaItemFormatInfo? {
        if (videoId == null)
            return null

        // The playback wants it right now: a prefetch of this video is kept and sped up, a prefetch of another one is cancelled
        PlaybackPrefetch.claim(videoId)

        try {
            synchronized(lock) {
                //videoId = "K04WmBtVsOs"; // the testing video: Memories of Memories

                val cachedEntry = findEntry(videoId)

                if (cachedEntry != null) {
                    mIsUnplayable = false // only playable ones are cached
                    putPlaybackEntry(cachedEntry) // a prefetched video is played now
                    return cachedEntry.formatInfo
                }

                checkSigned()

                val formatInfo = firstPlayable(videoId, clickTrackingParams)

                mIsUnplayable = formatInfo?.isUnplayable ?: true

                createEntry(formatInfo, clickTrackingParams)?.let { putPlaybackEntry(it) }

                return formatInfo
            }
        } finally {
            ReloadPlaybackGate.reset(videoId)
        }
    }

    @JvmStatic
    fun switchNextClient(force: Boolean) {
        // Try to reset pot cache for the last video
        if (!force && !mIsUnplayable && (mActualClient?.let { PoTokenGate.resetCache(it.first) } ?: false)) {
            return
        }

        // And last, try to switch the client
        switchNextClientInt()
    }

    @JvmStatic
    fun resetClient() {
        resetClientInt()
        PoTokenGate.resetCache()
    }

    @JvmStatic
    fun invalidateCache() {
        synchronized(cacheLock) {
            mPlaybackEntries.clear()
            mPrefetchedEntries.clear()
        }
    }

    /**
     * MOD: the format info for a history update of the video: from the cache (a played or prefetched video) or fetched.<br/>
     * Unlike [getFormatInfo], doesn't claim (a prefetch of the next video goes on). The auth sync (a /player fetch) goes with
     * the video's own nonce, see [getClientPlaybackNonce].
     */
    @JvmStatic
    fun getFormatInfoForHistory(videoId: String?): MediaItemFormatInfo? {
        if (videoId == null)
            return null

        synchronized(lock) {
            var entry = findEntry(videoId)

            if (entry == null) {
                checkSigned()
                val formatInfo = firstPlayable(videoId, null)
                entry = createEntry(formatInfo, null) ?: return formatInfo
                putPlaybackEntry(entry)
            }

            entry.cpn?.let { AppService.instance().setClientPlaybackNonce(it) }
            syncWithAuthInfoIfNeeded(entry.formatInfo)

            return entry.formatInfo
        }
    }

    /**
     * MOD: the playback nonce of the video's /player fetch (the tracking of its history must use it), null if not cached
     */
    @JvmStatic
    fun getClientPlaybackNonce(videoId: String?): String? {
        return findEntry(videoId)?.cpn
    }

    /**
     * Fetch the format info in advance (no playback, no history). Runs on the prefetch thread; the thread interrupt cancels it.
     *
     * @return true when the info of the video is in the cache after the call
     */
    @JvmStatic
    fun prefetchFormatInfo(videoId: String, clickTrackingParams: String?): Boolean {
        synchronized(lock) {
            if (findEntry(videoId) != null) {
                return true
            }

            if (Thread.currentThread().isInterrupted) {
                return false
            }

            checkSigned()

            // A single pass without fallbacks: the playback is able to look for the playable one by itself
            val formatInfo = firstInfoWith(videoId, clickTrackingParams, true) { !it.isUnplayable() }

            if (formatInfo == null || Thread.currentThread().isInterrupted) {
                // The played videos keep their own nonces (see Entry): their cache stays valid
                return false
            }

            val entry = createEntry(formatInfo, clickTrackingParams) ?: return false

            putEntry(mPrefetchedEntries, entry, PREFETCH_CACHE_SIZE)

            return true
        }
    }

    @JvmStatic
    fun switchNextSubtitle() {
        getVideoInfoService().switchNextSubtitle()
    }

    @JvmStatic
    fun allowRestrictedVideos(allow: Boolean) {
        getVideoInfoService().allowRestrictedVideos(allow)
    }

    @JvmStatic
    fun syncWithAuthInfoIfNeeded(formatInfo: MediaItemFormatInfo?) {
        if (formatInfo == null) {
            return
        }

        if (shouldBeSynced(formatInfo) && !formatInfo.isSynced()) {
            val videoInfo = getVideoInfoService().getAuthVideoInfo(formatInfo.getVideoId(), formatInfo.getClickTrackingParams())
            formatInfo.sync(YouTubeMediaItemFormatInfo.from(videoInfo))
        }

        if (shouldBeSynced(formatInfo)) { // still not synced
            throw IllegalStateException("Update history error: the format should be synced first")
        }
    }

    private fun shouldBeSynced(formatInfo: MediaItemFormatInfo): Boolean {
        return !formatInfo.isAuth() && !formatInfo.isUnplayable() && getSignInService().isSigned
    }

    private fun firstPlayable(videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        return firstInfoWith(videoId, clickTrackingParams) { !it.isUnplayable() }
            ?: firstInfoWith(videoId, clickTrackingParams) { it.urlFormats != null } // fallback to regular formats (480p)
            ?: firstInfoWith(videoId, clickTrackingParams) { true } // fallback to error result
    }

    private fun firstInfoWith(videoId: String, clickTrackingParams: String?, infoTester: (MediaItemFormatInfo) -> Boolean): MediaItemFormatInfo? {
        return firstInfoWith(videoId, clickTrackingParams, false, infoTester)
    }

    private fun firstInfoWith(videoId: String, clickTrackingParams: String?, cancellable: Boolean, infoTester: (MediaItemFormatInfo) -> Boolean): MediaItemFormatInfo? {
        val beginClient = getClient()
        var nextClient = beginClient

        do {
            if (cancellable && Thread.currentThread().isInterrupted) {
                return null
            }

            // NOTE: History fix. CPN should be unique per each /player fetch
            AppService.instance().resetClientPlaybackNonce()

            val result = getProvider(nextClient)(nextClient.first, videoId, clickTrackingParams)

            if (result != null && infoTester(result)) {
                persistRecentTypeIfNeeded(nextClient, result)
                return result
            }

            nextClient = Helpers.getNextValue(CLIENT_LIST, nextClient)
        } while (nextClient != beginClient)

        return null
    }

    private fun getProvider(client: Pair<AppClient, ProviderType>): (AppClient, String, String?) -> MediaItemFormatInfo? {
        return if (client.second == ProviderType.INNERTUBE)
            mInnertubeProvider
        else
            mLegacyProvider
    }

    private fun getFormatInfoInnertube(client: AppClient, videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        return InnertubeService.createFormatInfo(client, videoId)
    }

    private fun getFormatInfoLegacy(client: AppClient, videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        val videoInfo = getVideoInfoService().getVideoInfo(client, videoId, clickTrackingParams)

        return YouTubeMediaItemFormatInfo.from(videoInfo)
    }

    private fun findEntry(videoId: String?): Entry? {
        if (videoId == null)
            return null

        synchronized(cacheLock) {
            return (mPlaybackEntries[videoId] ?: mPrefetchedEntries[videoId])?.takeIf { it.formatInfo.isCacheActual() }
        }
    }

    /**
     * Right after the fetch: the nonce of the app service is the one the fetch used (it's reset before each fetch, under the lock)
     */
    private fun createEntry(formatInfo: MediaItemFormatInfo?, clickTrackingParams: String?): Entry? {
        if (formatInfo == null || formatInfo.isUnplayable() || formatInfo.getVideoId() == null) {
            return null
        }

        formatInfo.setClickTrackingParams(clickTrackingParams)

        return Entry(formatInfo, AppService.instance().getClientPlaybackNonce())
    }

    private fun putPlaybackEntry(entry: Entry) {
        synchronized(cacheLock) {
            mPrefetchedEntries.remove(entry.formatInfo.getVideoId())
            putEntry(mPlaybackEntries, entry, PLAYBACK_CACHE_SIZE)
        }
    }

    private fun putEntry(entries: LinkedHashMap<String, Entry>, entry: Entry, maxSize: Int) {
        val videoId = entry.formatInfo.getVideoId() ?: return

        synchronized(cacheLock) {
            entries.remove(videoId)
            entries[videoId] = entry // the newest is the last

            while (entries.size > maxSize) {
                entries.remove(entries.keys.first())
            }
        }
    }

    private fun checkSigned() {
        getSignInService().checkAuth()
    }

    private fun getSignInService(): YouTubeSignInService {
        return YouTubeSignInService.instance()
    }

    private fun getVideoInfoService(): VideoInfoService {
        return VideoInfoService.instance()
    }

    private fun getData(): MediaServiceData {
        return MediaServiceData.instance()
    }

    private fun getClient(): Pair<AppClient, ProviderType> {
        return mNextClient ?: CLIENT_LIST[0]
    }

    @JvmStatic
    fun getActualClient(): AppClient {
        return (mNextClient ?: CLIENT_LIST[0]).first
    }

    private fun switchNextClientInt() {
        mNextClient = Helpers.getNextValue(CLIENT_LIST, mActualClient)
    }

    private fun resetClientInt() {
        mNextClient = null
        mActualClient = CLIENT_LIST[0]
        persistClient()
    }

    private fun persistClient() {
        if (!GlobalPreferences.isInitialized()) {
            return;
        }

        val appClient = mActualClient?.first

        val ordinal = appClient?.ordinal ?: -1

        if (getData().clientType != ordinal)
            getData().clientType = ordinal
    }

    private fun persistRecentTypeIfNeeded(client: Pair<AppClient, ProviderType>, videoInfo: MediaItemFormatInfo?) {
        if (videoInfo == null || videoInfo.isUnplayable() || client == mActualClient) {
            return
        }

        mActualClient = client
        persistClient()
    }
}