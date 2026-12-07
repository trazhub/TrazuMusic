package rs.ytm.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Headphones unplugged: pause rather than play out loud. */
public class NoisyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        PlayService.commands.add("pause");
    }
}
