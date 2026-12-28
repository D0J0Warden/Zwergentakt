//! Lädt auf Wunsch das MSI einer neueren Version von GitHub und startet das Installationsprogramm von Windows.
//! Adresse und Dateiname stehen hier fest, von der Oberfläche kommen nur Version und Prüfsumme aus dem Release.
use std::fs;
use std::os::windows::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::Command;

use sha2::{Digest, Sha256};
use tauri::{AppHandle, Manager};

use crate::text;

const FROM: &str = "https://github.com/D0J0Warden/Zwergentakt/releases/download";
/// Ohne diese Angabe blitzt ein schwarzes Fenster auf.
const CREATE_NO_WINDOW: u32 = 0x0800_0000;

/// Zahlen einer Version wie 5.10, ohne Nullen am Ende.
fn numbers(version: &str) -> Option<Vec<u32>> {
    let mut n = version.split('.').map(|p| if p.len() <= 4 && p.bytes().all(|b| b.is_ascii_digit()) { p.parse().ok() } else { None }).collect::<Option<Vec<u32>>>()?;
    while n.last() == Some(&0) {
        n.pop();
    }
    Some(n)
}

fn file(app: &AppHandle, version: &str) -> Result<PathBuf, String> {
    numbers(version).ok_or("unbekannte Version")?;
    Ok(app.path().app_cache_dir().map_err(text)?.join("update").join(format!("Zwergentakt-Windows-{version}.msi")))
}

fn matches(file: &Path, sum: &str) -> Result<bool, String> {
    let digest: String = Sha256::digest(fs::read(file).map_err(text)?).iter().map(|b| format!("{b:02x}")).collect();
    Ok(digest == sum)
}

/// Programme aus dem Ordner von Windows, nie aus dem aktuellen Ordner.
fn system(program: &str) -> Command {
    let root = std::env::var_os("SystemRoot").unwrap_or_else(|| "C:\\Windows".into());
    Command::new(Path::new(&root).join("System32").join(program))
}

/// Lädt absichtlich langsam, damit das Internet für alle frei bleibt, etwa 15 Sekunden. Behält nur eine Datei, deren Prüfsumme stimmt.
#[tauri::command]
pub async fn load_update(app: AppHandle, version: String, sum: String) -> Result<(), String> {
    let file = file(&app, &version)?;
    if file.exists() && matches(&file, &sum)? {
        return Ok(());
    }
    let dir = file.parent().ok_or("kein Ordner")?;
    // Räumt auch ältere Downloads weg.
    let _ = fs::remove_dir_all(dir);
    fs::create_dir_all(dir).map_err(text)?;
    // curl gehört seit 2018 zu Windows und nutzt dessen Zertifikate und Proxy.
    let done = system("curl.exe")
        .args(["--fail", "--silent", "--location", "--proto", "=https", "--proto-redir", "=https", "--connect-timeout", "20", "--max-time", "900", "--max-filesize", "100000000", "--limit-rate", "500K", "--output"])
        .arg(&file)
        .arg(format!("{FROM}/V{version}/Zwergentakt-Windows-{version}.msi"))
        .creation_flags(CREATE_NO_WINDOW)
        .status()
        .map_err(text)?;
    if !done.success() {
        let _ = fs::remove_file(&file);
        return Err(format!("Laden fehlgeschlagen, {done}"));
    }
    if !matches(&file, &sum)? {
        let _ = fs::remove_file(&file);
        return Err("Prüfsumme stimmt nicht".into());
    }
    Ok(())
}

/// Windows fragt vor der Installation nach Erlaubnis und öffnet das Programm danach wieder.
#[tauri::command]
pub async fn install_update(app: AppHandle, version: String, sum: String) -> Result<(), String> {
    let file = file(&app, &version)?;
    if numbers(&version) <= numbers(&app.package_info().version.to_string()) {
        return Err("nicht neuer".into());
    }
    if !matches(&file, &sum)? {
        return Err("Prüfsumme stimmt nicht".into());
    }
    system("msiexec.exe").arg("/i").arg(&file).args(["/passive", "/norestart", "AUTOLAUNCHAPP=True"]).spawn().map_err(text)?;
    app.exit(0);
    Ok(())
}
