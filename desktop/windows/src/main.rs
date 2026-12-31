//! Fenster für die Browser-App unter Windows. Dateien liest und schreibt sie nur, wenn sie vorher im Dateidialog gewählt wurden.
#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod update;

use std::collections::BTreeSet;
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::Mutex;

use percent_encoding::percent_decode_str;
use serde::Serialize;
use tauri::ipc::{InvokeBody, Request, Response};
use tauri::{AppHandle, Manager, State};
use tauri_plugin_dialog::{DialogExt, FilePath};
use tauri_plugin_notification::NotificationExt;
use tauri_plugin_opener::OpenerExt;

/// Dateien und Ordner, die jemand im Dialog gewählt hat. Die Liste überlebt einen Neustart.
struct Chosen {
    paths: Mutex<BTreeSet<PathBuf>>,
    file: PathBuf,
}

impl Chosen {
    fn load(file: PathBuf) -> Self {
        let paths = fs::read(&file).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
        Chosen { paths: Mutex::new(paths), file }
    }

    fn add(&self, path: &Path) -> Result<(), String> {
        let mut paths = self.paths.lock().unwrap();
        paths.insert(path.to_path_buf());
        if let Some(dir) = self.file.parent() {
            fs::create_dir_all(dir).map_err(text)?;
        }
        fs::write(&self.file, serde_json::to_vec(&*paths).map_err(text)?).map_err(text)
    }

    /// Erlaubt sind die gewählten Dateien selbst und Dateien direkt in einem gewählten Ordner.
    fn check(&self, path: &str) -> Result<PathBuf, String> {
        let path = PathBuf::from(path);
        let paths = self.paths.lock().unwrap();
        if paths.contains(&path) || path.file_name().is_some() && path.parent().is_some_and(|p| paths.contains(p)) {
            return Ok(path);
        }
        Err("nicht gewählt".into())
    }
}

#[derive(Serialize)]
struct Picked {
    path: String,
    name: String,
}

fn text(e: impl std::fmt::Display) -> String {
    e.to_string()
}

fn picked(chosen: &Chosen, file: FilePath) -> Result<Picked, String> {
    let path = file.into_path().map_err(text)?;
    chosen.add(&path)?;
    let name = path.file_name().map(|n| n.to_string_lossy().into_owned()).unwrap_or_else(|| path.to_string_lossy().into_owned());
    Ok(Picked { path: path.to_string_lossy().into_owned(), name })
}

#[tauri::command]
async fn pick(app: AppHandle, chosen: State<'_, Chosen>, many: bool) -> Result<Vec<Picked>, String> {
    let dialog = app.dialog().file();
    let files = if many { dialog.blocking_pick_files().unwrap_or_default() } else { dialog.blocking_pick_file().into_iter().collect() };
    files.into_iter().map(|f| picked(&chosen, f)).collect()
}

#[tauri::command]
async fn pick_new(app: AppHandle, chosen: State<'_, Chosen>, name: String) -> Result<Option<Picked>, String> {
    let ending = Path::new(&name).extension().map(|e| e.to_string_lossy().into_owned());
    let mut dialog = app.dialog().file().set_file_name(&name);
    if let Some(e) = &ending {
        dialog = dialog.add_filter(e.to_uppercase(), &[e.as_str()]);
    }
    dialog.blocking_save_file().map(|f| picked(&chosen, f)).transpose()
}

#[tauri::command]
async fn pick_folder(app: AppHandle, chosen: State<'_, Chosen>) -> Result<Option<Picked>, String> {
    app.dialog().file().blocking_pick_folder().map(|f| picked(&chosen, f)).transpose()
}

#[tauri::command]
async fn read(chosen: State<'_, Chosen>, path: String) -> Result<Response, String> {
    Ok(Response::new(fs::read(chosen.check(&path)?).map_err(text)?))
}

/// Schreibt in dieselbe Datei, statt sie zu ersetzen: Google Drive würde sonst die Freigabe verlieren.
#[tauri::command]
async fn write(chosen: State<'_, Chosen>, request: Request<'_>) -> Result<(), String> {
    let path = request.headers().get("path").and_then(|p| p.to_str().ok()).ok_or("Pfad fehlt")?;
    let path = chosen.check(&percent_decode_str(path).decode_utf8().map_err(text)?)?;
    match request.body() {
        InvokeBody::Raw(data) => fs::write(path, data).map_err(text),
        _ => Err("Inhalt fehlt".into()),
    }
}

#[tauri::command]
async fn erase(chosen: State<'_, Chosen>, path: String) -> Result<(), String> {
    fs::remove_file(chosen.check(&path)?).map_err(text)
}

#[tauri::command]
fn open(app: AppHandle, url: String) -> Result<(), String> {
    if !["https:", "http:", "mailto:", "tel:", "sms:"].iter().any(|s| url.starts_with(s)) {
        return Err("unbekannte Adresse".into());
    }
    app.opener().open_url(url, None::<&str>).map_err(text)
}

#[tauri::command]
fn notify(app: AppHandle, title: String, body: String) -> Result<(), String> {
    app.notification().builder().title(title).body(body).show().map_err(text)
}

/// Vollbild an oder aus, zurück kommt der neue Stand.
#[tauri::command]
fn full(window: tauri::WebviewWindow, on: bool) -> Result<bool, String> {
    window.set_fullscreen(on).map_err(text)?;
    Ok(on)
}

fn main() {
    tauri::Builder::default()
        // Zwei Fenster würden sich gegenseitig alte Stände überschreiben.
        .plugin(tauri_plugin_single_instance::init(|app, _, _| {
            if let Some(w) = app.get_webview_window("main") {
                let _ = w.unminimize();
                let _ = w.set_focus();
            }
        }))
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_notification::init())
        .plugin(tauri_plugin_opener::init())
        .setup(|app| {
            app.manage(Chosen::load(app.path().app_data_dir()?.join("dateien.json")));
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![pick, pick_new, pick_folder, read, write, erase, open, notify, full, update::load_update, update::install_update])
        .run(tauri::generate_context!())
        .expect("Zwergentakt konnte nicht starten");
}
