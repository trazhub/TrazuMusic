//! The lyrics server's Turnstile challenge needs a webview, which Android doesn't have here yet.

use std::path::PathBuf;

pub const FLAG: &str = "--turnstile";

pub fn obtain(_profile_dir: PathBuf) -> anyhow::Result<String> {
    anyhow::bail!("the lyrics challenge needs a web view, which isn't available on Android yet")
}

pub fn child_main(_profile_dir: PathBuf) {}
