package rs.ytm.android;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.Bundle;
import android.os.PowerManager;
import android.service.media.MediaBrowserService;

/**
 * Keeps the process alive while a song is loaded, and shows it everywhere Android shows what
 * plays: a notification with buttons, the lock screen, Bluetooth and headset controls.
 */
public class PlayService extends MediaBrowserService {
    static final java.util.concurrent.ConcurrentLinkedQueue<String> commands = new java.util.concurrent.ConcurrentLinkedQueue<String>();

    // The service is exported for Android Auto, so its own buttons carry a secret only this process knows.
    private static final String KEY = java.util.UUID.randomUUID().toString();
    private static boolean askedNotify;

    /** Another app took the audio for good: the next play asks for it again. */
    static void focusLost() {
        PlayService s = instance;
        if (s != null) s.dropFocus();
    }

    private PowerManager.WakeLock lock;
    private MediaSession session;
    private AudioFocusRequest focus;
    private NoisyReceiver noisy;
    private String artUrl = "";
    private android.graphics.Bitmap artBitmap;
    private volatile String artWanted = "";

    /** A button or control used outside the app: "prev", "next", "toggle", "play", "pause" or "seek:<ms>"; null if none. */
    public static String takeCommand() {
        return commands.poll();
    }

    /** Called from Rust when the song, the play state or the position (a seek) changes. */
    public static void update(Activity act, String title, String artist, String art, String lyric, boolean playing, long posMs, long durMs) {
        // Asked once per launch: after "Don't allow", every song change would ask again.
        if (Build.VERSION.SDK_INT >= 33 && !askedNotify && act.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            askedNotify = true;
            act.requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        Intent i = new Intent(act, PlayService.class);
        i.putExtra("title", title);
        i.putExtra("artist", artist);
        i.putExtra("art", art);
        i.putExtra("lyric", lyric);
        i.putExtra("playing", playing);
        i.putExtra("pos", posMs);
        i.putExtra("dur", durMs);
        act.startForegroundService(i);
    }

    public static void stop(Activity act) {
        act.stopService(new Intent(act, PlayService.class));
    }

    private PendingIntent button(String action, int code) {
        Intent i = new Intent(this, PlayService.class);
        i.setAction(action);
        i.putExtra("k", KEY);
        return PendingIntent.getForegroundService(this, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification.Action action(int icon, String label, String action, int code) {
        return new Notification.Action.Builder(Icon.createWithResource(this, icon), label, button(action, code)).build();
    }

    private void takeFocus() {
        if (focus != null) return;
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build())
            .setOnAudioFocusChangeListener(new FocusCb())
            .build();
        am.requestAudioFocus(focus);
    }

    private void dropFocus() {
        if (focus == null) return;
        ((AudioManager) getSystemService(Context.AUDIO_SERVICE)).abandonAudioFocusRequest(focus);
        focus = null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        session = new MediaSession(this, "ytm-rs");
        session.setCallback(new MediaCb());
        session.setActive(true);
        setSessionToken(session.getSessionToken());
        instance = this;
        noisy = new NoisyReceiver();
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    // What the car's browse screens list, as the app last sent it: {"q": [...], "h": [...]}.
    private static volatile String browse = "{}";
    private static volatile PlayService instance;

    /** Called from Rust when the queue or the history changed. */
    public static void setBrowse(String json) {
        browse = json;
        PlayService s = instance;
        if (s != null) {
            s.notifyChildrenChanged("queue");
            s.notifyChildrenChanged("history");
        }
    }

    // Android Auto and other media apps browse through here.
    @Override
    public BrowserRoot onGetRoot(String clientPackageName, int clientUid, Bundle rootHints) {
        return new BrowserRoot("root", null);
    }

    private static android.media.browse.MediaBrowser.MediaItem item(String id, String title, String sub, String icon, int flags) {
        android.media.MediaDescription.Builder d = new android.media.MediaDescription.Builder()
            .setMediaId(id)
            .setTitle(title)
            .setSubtitle(sub);
        if (icon != null && icon.length() > 0) d.setIconUri(android.net.Uri.parse(icon));
        return new android.media.browse.MediaBrowser.MediaItem(d.build(), flags);
    }

    @Override
    public void onLoadChildren(String parentId, Result<java.util.List<android.media.browse.MediaBrowser.MediaItem>> result) {
        java.util.List<android.media.browse.MediaBrowser.MediaItem> out = new java.util.ArrayList<android.media.browse.MediaBrowser.MediaItem>();
        try {
            if (parentId.equals("root")) {
                out.add(item("queue", "Up next", "Playing now and coming up", null, android.media.browse.MediaBrowser.MediaItem.FLAG_BROWSABLE));
                out.add(item("history", "Recently played", "Songs you played lately", null, android.media.browse.MediaBrowser.MediaItem.FLAG_BROWSABLE));
            } else {
                boolean queue = parentId.equals("queue");
                org.json.JSONArray a = new org.json.JSONObject(browse).optJSONArray(queue ? "q" : "h");
                for (int i = 0; a != null && i < a.length(); i++) {
                    org.json.JSONObject o = a.getJSONObject(i);
                    String u = o.isNull("u") ? "" : o.optString("u");
                    out.add(item((queue ? "q:" : "h:") + o.getString("id"), o.getString("t"), o.optString("a"), u, android.media.browse.MediaBrowser.MediaItem.FLAG_PLAYABLE));
                }
            }
        } catch (Exception e) {
        }
        result.sendResult(out);
    }

    public int onStartCommand(Intent intent, int flags, int startId) {
        String act = intent == null ? null : intent.getAction();
        if (act != null) {
            if (intent == null || !KEY.equals(intent.getStringExtra("k"))) return START_NOT_STICKY;
            // A notification button: pass it to the app, leave the notification as it is.
            commands.add(act);
            return START_NOT_STICKY;
        }
        String title = intent == null ? "" : intent.getStringExtra("title");
        String artist = intent == null ? "" : intent.getStringExtra("artist");
        boolean playing = intent != null && intent.getBooleanExtra("playing", true);
        long pos = intent == null ? 0 : intent.getLongExtra("pos", 0);
        long dur = intent == null ? 0 : intent.getLongExtra("dur", 0);
        String art = intent == null ? "" : intent.getStringExtra("art");
        if (art == null) art = "";
        if (!art.equals(artUrl)) {
            artUrl = art;
            artBitmap = null;
            if (art.length() > 0) fetchArt(art);
        }

        String lyric = intent == null ? "" : intent.getStringExtra("lyric");
        if (lyric == null) lyric = "";
        // The car shows title and artist and has no lyrics view: the line sung takes the artist's place.
        MediaMetadata.Builder meta = new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, lyric.length() > 0 ? "♪ " + lyric : artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, artist);
        if (dur > 0) meta.putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
        if (artBitmap != null) {
            meta.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artBitmap);
            meta.putBitmap(MediaMetadata.METADATA_KEY_ART, artBitmap);
        }
        session.setMetadata(meta.build());
        session.setPlaybackState(new PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO)
            .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, playing ? 1f : 0f)
            .build());

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("playback", "Playback", NotificationManager.IMPORTANCE_LOW));
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, "playback")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(pi)
            .setLargeIcon(artBitmap)
            .setOngoing(playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(action(android.R.drawable.ic_media_previous, "Previous", "prev", 1))
            .addAction(action(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, playing ? "Pause" : "Play", "toggle", 2))
            .addAction(action(android.R.drawable.ic_media_next, "Next", "next", 3))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2))
            .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, 2); // FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            startForeground(1, n);
        }
        if (playing) {
            takeFocus();
            if (lock == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ytm:playback");
                lock.acquire();
            }
        } else if (lock != null) {
            lock.release();
            lock = null;
        }
        return START_NOT_STICKY;
    }

    /** Downloads the cover off the main thread, then adds it to what the session shows. */
    private void fetchArt(String url) {
        artWanted = url;
        new ArtFetch(this, url).start();
    }

    static class ArtFetch extends Thread {
        private final PlayService svc;
        private final String url;

        ArtFetch(PlayService s, String u) {
            svc = s;
            url = u;
        }

        @Override
        public void run() {
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(c.getInputStream());
                if (b != null) svc.artReady(url, b);
            } catch (Exception e) {
            }
        }
    }

    void artReady(String url, android.graphics.Bitmap b) {
        if (!url.equals(artWanted) || session == null) return;
        artBitmap = b;
        MediaMetadata m = session.getController().getMetadata();
        MediaMetadata.Builder nb = m == null ? new MediaMetadata.Builder() : new MediaMetadata.Builder(m);
        nb.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, b);
        nb.putBitmap(MediaMetadata.METADATA_KEY_ART, b);
        session.setMetadata(nb.build());
    }

    /**
     * The app was swiped away from recents. The native app can't start again inside this process,
     * so music stops and the process ends: the next launch starts clean, like after a force close.
     */
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        stopForeground(true);
        stopSelf();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    @Override
    public void onDestroy() {
        if (lock != null && lock.isHeld()) lock.release();
        lock = null;
        dropFocus();
        if (instance == this) instance = null;
        if (noisy != null) {
            unregisterReceiver(noisy);
            noisy = null;
        }
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return super.onBind(intent);
    }
}
