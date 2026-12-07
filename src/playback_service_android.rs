//! Android foreground service (`PlayService.java`): keeps the process running, and shows a
//! notification with previous, play/pause and next buttons, while a song is loaded.

use std::sync::Mutex;

use jni::objects::{JClass, JObject, JString, JValue};
use jni::{JNIEnv, JavaVM};

/// What the service was last told: (loaded, playing, title), and where the position then was.
static LAST: Mutex<Option<(bool, bool, String, String, u64, String)>> = Mutex::new(None);
static SENT: Mutex<Option<(u64, std::time::Instant)>> = Mutex::new(None);

/// `PlayService`, loaded once through the app's class loader (the system one can't see it).
static CLASS: std::sync::OnceLock<jni::objects::GlobalRef> = std::sync::OnceLock::new();

/// Runs `f` with the service class and the activity. Called every frame from the UI thread, so:
/// the thread stays attached to Java rather than attaching each time, the class is looked up
/// once, and every Java reference `f` makes is freed when it returns (a thread that never goes
/// back to Java never frees them otherwise, and a long session would run out).
fn with_class<R>(f: impl FnOnce(&mut JNIEnv, &JClass, &JObject) -> Result<R, String>) -> Result<R, String> {
    let app = crate::ANDROID_APP.get().ok_or("no activity")?;
    let vm = unsafe { JavaVM::from_raw(app.vm_as_ptr() as *mut _) }.map_err(|e| e.to_string())?;
    let mut env = vm.attach_current_thread_permanently().map_err(|e| e.to_string())?;
    let activity = unsafe { JObject::from_raw(app.activity_as_ptr() as *mut _) };
    let out = env
        .with_local_frame(32, |env| -> jni::errors::Result<Result<R, String>> {
            let class = match CLASS.get() {
                Some(c) => c,
                None => {
                    let loader = env.call_method(&activity, "getClassLoader", "()Ljava/lang/ClassLoader;", &[])?.l()?;
                    let name = env.new_string("rs.ytm.android.PlayService")?;
                    let class = env.call_method(&loader, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;", &[JValue::Object(&name)])?.l()?;
                    let global = env.new_global_ref(class)?;
                    CLASS.get_or_init(|| global)
                }
            };
            let class: &JClass = class.as_obj().into();
            Ok(f(env, class, &activity))
        })
        .map_err(|e| format!("{e:?}"))
        .and_then(|r| r);
    if env.exception_check().unwrap_or(false) {
        let _ = env.exception_clear();
    }
    out
}

/// Follows the player: the service and its notification stay while a song is loaded.
pub fn sync(loaded: bool, playing: bool, title: &str, artist: &str, art: &str, lyric: &str, pos_ms: u64, dur_ms: u64) {
    {
        let mut last = LAST.lock().unwrap();
        let mut sent = SENT.lock().unwrap();
        let now = (loaded, playing, if loaded { title.to_owned() } else { String::new() }, if loaded { art.to_owned() } else { String::new() }, dur_ms / 1000, if loaded { lyric.to_owned() } else { String::new() });
        // Android moves the position along by itself while playing; a seek (or a stall) breaks that.
        let drifted = sent.is_some_and(|(p, at)| {
            let expected = if playing { p + at.elapsed().as_millis() as u64 } else { p };
            expected.abs_diff(pos_ms) > 2000
        });
        if last.as_ref() == Some(&now) && !drifted {
            return;
        }
        *last = Some(now);
        *sent = Some((pos_ms, std::time::Instant::now()));
    }
    let res = with_class(|env, class, activity| {
        if loaded {
            let t = env.new_string(title).map_err(|e| e.to_string())?;
            let a = env.new_string(artist).map_err(|e| e.to_string())?;
            let u = env.new_string(art).map_err(|e| e.to_string())?;
            let ly = env.new_string(lyric).map_err(|e| e.to_string())?;
            env.call_static_method(
                class,
                "update",
                "(Landroid/app/Activity;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ZJJ)V",
                &[JValue::Object(activity), JValue::Object(&t), JValue::Object(&a), JValue::Object(&u), JValue::Object(&ly), JValue::Bool(playing as u8), JValue::Long(pos_ms as i64), JValue::Long(dur_ms as i64)],
            )
        } else {
            env.call_static_method(class, "stop", "(Landroid/app/Activity;)V", &[JValue::Object(activity)])
        }
        .map(|_| ())
        .map_err(|e| format!("{e:?}"))
    });
    if let Err(e) = res {
        log::warn!("playback service: {e}");
    }
}

/// Back on the app's first screen: leaves for the home screen, as other apps do, and the music
/// goes on (closing the activity would end the process).
pub fn to_background() {
    let res = with_class(|env, _, activity| env.call_method(activity, "moveTaskToBack", "(Z)Z", &[JValue::Bool(1)]).map(|_| ()).map_err(|e| format!("{e:?}")));
    if let Err(e) = res {
        log::warn!("back to home: {e}");
    }
}

static BROWSE: Mutex<Option<u64>> = Mutex::new(None);

/// What the car's browse screens list. `sig` says when it changed, so `json` is built only then:
/// {"q": [...up next], "h": [...recently played]}, each song {"id", "t", "a", "u"}.
pub fn publish_browse(sig: u64, json: impl FnOnce() -> String) {
    {
        let mut last = BROWSE.lock().unwrap();
        if *last == Some(sig) {
            return;
        }
        *last = Some(sig);
    }
    let json = json();
    let res = with_class(|env, class, _| {
        let s = env.new_string(&json).map_err(|e| e.to_string())?;
        env.call_static_method(class, "setBrowse", "(Ljava/lang/String;)V", &[JValue::Object(&s)]).map(|_| ()).map_err(|e| format!("{e:?}"))
    });
    if let Err(e) = res {
        log::warn!("browse tree: {e}");
    }
}

/// A notification button pressed since the last call: "prev", "toggle" or "next".
pub fn take_command() -> Option<String> {
    with_class(|env, class, _| {
        let r = env.call_static_method(class, "takeCommand", "()Ljava/lang/String;", &[]).and_then(|v| v.l()).map_err(|e| format!("{e:?}"))?;
        if r.is_null() {
            return Ok(None);
        }
        let s: String = env.get_string(&JString::from(r)).map_err(|e| e.to_string())?.into();
        Ok(Some(s))
    })
    .ok()
    .flatten()
}
