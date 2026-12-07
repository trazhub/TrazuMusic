package rs.ytm.android;

import android.media.session.MediaSession;

/** Lock-screen, headset and Bluetooth buttons: handed to the app as commands. */
public class MediaCb extends MediaSession.Callback {
    @Override public void onPlay() { PlayService.commands.add("play"); }
    @Override public void onPause() { PlayService.commands.add("pause"); }
    @Override public void onSkipToNext() { PlayService.commands.add("next"); }
    @Override public void onSkipToPrevious() { PlayService.commands.add("prev"); }
    @Override public void onSeekTo(long pos) { PlayService.commands.add("seek:" + pos); }
    @Override public void onPlayFromMediaId(String id, android.os.Bundle extras) { PlayService.commands.add("play:" + id); }
}
