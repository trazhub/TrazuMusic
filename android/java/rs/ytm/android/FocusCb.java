package rs.ytm.android;

import android.media.AudioManager;

/** Another app (a call, a video) takes the audio: pause, and carry on after a short interruption. */
public class FocusCb implements AudioManager.OnAudioFocusChangeListener {
    private boolean pausedByUs;

    @Override
    public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            pausedByUs = change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT;
            PlayService.commands.add("pause");
            if (change == AudioManager.AUDIOFOCUS_LOSS) PlayService.focusLost();
        } else if (change == AudioManager.AUDIOFOCUS_GAIN && pausedByUs) {
            pausedByUs = false;
            PlayService.commands.add("play");
        }
    }
}
