//! Sign-in on Android: a WebView laid over the activity (`android/java/rs/ytm/android/Login.java`).
//! Rust starts it through JNI and polls for the outcome; the Java side hands back the session
//! cookies once the flow lands on the service's site.

use std::path::PathBuf;
use std::time::Duration;

use jni::objects::{JClass, JObject, JString, JValue};
use jni::{JNIEnv, JavaVM};

#[derive(Clone, Copy)]
pub enum Site {
    Google,
    Spotify,
}

pub enum Outcome {
    Cookie(String),
    Cancelled,
    Failed(String),
}

pub const FLAG: &str = "--login";
pub const SPOTIFY_FLAG: &str = "--login-spotify";

impl Site {
    fn start(self) -> &'static str {
        match self {
            Site::Google => "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F",
            Site::Spotify => "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F",
        }
    }
    fn home(self) -> &'static str {
        match self {
            Site::Google => "https://music.youtube.com/",
            Site::Spotify => "https://open.spotify.com/",
        }
    }
    fn session_cookie(self) -> &'static str {
        match self {
            Site::Google => "SAPISID",
            Site::Spotify => "sp_dc",
        }
    }
}

fn login_class<'a>(env: &mut JNIEnv<'a>, activity: &JObject<'a>) -> jni::errors::Result<JClass<'a>> {
    let loader = env.call_method(activity, "getClassLoader", "()Ljava/lang/ClassLoader;", &[])?.l()?;
    let name = env.new_string("rs.ytm.android.Login")?;
    let class = env.call_method(&loader, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;", &[JValue::Object(&name)])?.l()?;
    Ok(JClass::from(class))
}

fn run(site: Site) -> Result<Outcome, String> {
    let app = crate::ANDROID_APP.get().ok_or("no activity")?;
    let vm = unsafe { JavaVM::from_raw(app.vm_as_ptr() as *mut _) }.map_err(|e| e.to_string())?;
    let mut env = vm.attach_current_thread().map_err(|e| e.to_string())?;
    let activity = unsafe { JObject::from_raw(app.activity_as_ptr() as *mut _) };
    let class = login_class(&mut env, &activity).map_err(|e| format!("{e:?}"))?;
    let url = env.new_string(site.start()).map_err(|e| e.to_string())?;
    let home = env.new_string(site.home()).map_err(|e| e.to_string())?;
    let cookie = env.new_string(site.session_cookie()).map_err(|e| e.to_string())?;
    env.call_static_method(
        &class,
        "start",
        "(Landroid/app/Activity;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V",
        &[JValue::Object(&activity), JValue::Object(&url), JValue::Object(&home), JValue::Object(&cookie), JValue::Bool(matches!(site, Site::Google) as u8)],
    )
    .map_err(|e| format!("{e:?}"))?;
    loop {
        std::thread::sleep(Duration::from_millis(300));
        let r = env.call_static_method(&class, "poll", "()Ljava/lang/String;", &[]).map_err(|e| format!("{e:?}"))?.l().map_err(|e| e.to_string())?;
        if r.is_null() {
            continue;
        }
        let text: String = env.get_string(&JString::from(r)).map_err(|e| e.to_string())?.into();
        return Ok(if let Some(c) = text.strip_prefix("cookie ") {
            Outcome::Cookie(c.to_owned())
        } else if let Some(e) = text.strip_prefix("failed ") {
            Outcome::Failed(e.to_owned())
        } else {
            Outcome::Cancelled
        });
    }
}

pub fn spawn(site: Site, _profile_dir: PathBuf, done: impl FnOnce(Outcome) + Send + 'static) {
    std::thread::Builder::new()
        .name("login".into())
        .spawn(move || done(run(site).unwrap_or_else(Outcome::Failed)))
        .expect("spawn login thread");
}

pub fn child_main(_site: Site, _profile_dir: PathBuf) {}

/// Signing out: forget the WebView's cookies so the next sign-in starts clean.
pub fn forget(profile_dir: &std::path::Path) {
    let _ = std::fs::remove_dir_all(profile_dir);
    let Some(app) = crate::ANDROID_APP.get() else { return };
    let Ok(vm) = (unsafe { JavaVM::from_raw(app.vm_as_ptr() as *mut _) }) else { return };
    let Ok(mut env) = vm.attach_current_thread() else { return };
    let activity = unsafe { JObject::from_raw(app.activity_as_ptr() as *mut _) };
    if let Ok(class) = login_class(&mut env, &activity) {
        let _ = env.call_static_method(&class, "forget", "(Landroid/app/Activity;)V", &[JValue::Object(&activity)]);
    }
}
