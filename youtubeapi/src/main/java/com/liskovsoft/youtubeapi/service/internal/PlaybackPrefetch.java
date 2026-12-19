package com.liskovsoft.youtubeapi.service.internal;

import android.os.Process;

import com.liskovsoft.sharedutils.mylogger.Log;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Prepares the focused video in advance: while the user is looking at a card, its /player answer is fetched in the background
 * (no playback and no history record: only the format info is asked), so a click on Play finds it in the cache.
 * <p>
 * Life cycle of one prefetch:
 * <ol>
 *     <li>{@link #focus} schedules the work after {@link #FOCUS_DELAY_MS}, so scrolling through a row fetches nothing;</li>
 *     <li>a new focus or {@link #suspend} cancels the work (the thread is interrupted, the client loop stops);</li>
 *     <li>{@link #claim} (the user clicked Play): the same video that is already being fetched is kept and sped up, anything else is cancelled.</li>
 * </ol>
 */
public final class PlaybackPrefetch {
    private static final String TAG = PlaybackPrefetch.class.getSimpleName();
    private static final long FOCUS_DELAY_MS = 800;
    private static final int VIDEO_ID_LENGTH = 11;
    private static final Object LOCK = new Object();
    private static final ScheduledThreadPoolExecutor WORKER = new ScheduledThreadPoolExecutor(1, runnable -> {
        Thread thread = new Thread(runnable, "SmartTube-Prefetch");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile boolean sEnabled = true;
    private static String sSelected;
    private static ScheduledFuture<?> sPending;
    private static boolean sStarted;
    private static boolean sClaimed;
    private static int sWorkerTid;

    static {
        WORKER.setRemoveOnCancelPolicy(true);
    }

    private PlaybackPrefetch() {
    }

    public static boolean isEnabled() {
        return sEnabled;
    }

    public static void setEnabled(boolean enabled) {
        sEnabled = enabled;

        if (!enabled) {
            cancelAll();
        }
    }

    /**
     * The card with the video is focused. Pass null when the focus left the videos (a section, a dialog...).
     */
    public static void focus(String videoId, String clickTrackingParams) {
        schedule(videoId, clickTrackingParams, true);
    }

    /**
     * MOD: the video the player will likely open next (the next video): fetched in advance whatever the focus option says
     * (it has its own option in the app).
     */
    public static void prefetch(String videoId, String clickTrackingParams) {
        schedule(videoId, clickTrackingParams, false);
    }

    private static void schedule(String videoId, String clickTrackingParams, boolean checkEnabled) {
        synchronized (LOCK) {
            if (videoId != null && videoId.equals(sSelected)) {
                return; // already scheduled or done
            }

            cancelLocked();

            if ((checkEnabled && !sEnabled) || videoId == null || videoId.length() != VIDEO_ID_LENGTH) {
                return;
            }

            sSelected = videoId;
            sPending = WORKER.schedule(() -> run(videoId, clickTrackingParams), FOCUS_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * The user wants to play the video right now.
     */
    public static void claim(String videoId) {
        synchronized (LOCK) {
            if (videoId != null && videoId.equals(sSelected) && sStarted) {
                // The work is on its way: let it finish, the playback waits for it on the format info lock. Speed it up.
                sClaimed = true;
                Process.setThreadPriority(sWorkerTid, Process.THREAD_PRIORITY_DEFAULT);
                return;
            }

            // Not started yet or another video: the playback will fetch by itself
            cancelLocked();
        }
    }

    /**
     * The list is gone (the screen is paused or destroyed): stop, unless the video is already claimed for playing.
     */
    public static void suspend() {
        synchronized (LOCK) {
            if (!sClaimed) {
                cancelLocked();
            }
        }
    }

    private static void cancelAll() {
        synchronized (LOCK) {
            cancelLocked();
        }
    }

    private static void cancelLocked() {
        if (sPending != null) {
            sPending.cancel(true); // interrupt: the client loop and the sockets stop
        }

        sSelected = null;
        sPending = null;
        sStarted = false;
        sClaimed = false;
    }

    private static void run(String videoId, String clickTrackingParams) {
        synchronized (LOCK) {
            if (!videoId.equals(sSelected)) {
                return; // cancelled while waiting for the lock
            }

            sStarted = true;
            sWorkerTid = Process.myTid();
        }

        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);

        long startTimeMs = System.currentTimeMillis();
        boolean done = false;
        String result;

        try {
            done = FormatInfoWrapper.prefetchFormatInfo(videoId, clickTrackingParams);
            result = done ? "done" : "skipped";
        } catch (Exception e) { // network errors are not a problem: the playback will retry by itself
            result = "failed " + e;
        }

        synchronized (LOCK) {
            sStarted = false;
            sWorkerTid = 0;

            if (!done && videoId.equals(sSelected)) {
                sSelected = null; // let the next focus try again
            }
        }

        Log.d(TAG, "Prefetch %s: %s in %s ms", videoId, result, System.currentTimeMillis() - startTimeMs);
    }
}
