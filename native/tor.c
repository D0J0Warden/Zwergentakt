/* Startet Tor im eigenen Prozess der App, siehe Tor.java. Gebaut ohne --enable-gpl und ohne den Teil, der Verkehr anderer weiterleitet. */
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "feature/api/tor_api.h"

static tor_main_configuration_t *cfg;

/* Richtet eine Verbindung zur Steuerung ein. Wird sie geschlossen, beendet sich Tor von selbst. -1 = ging nicht. */
JNIEXPORT jint JNICALL Java_app_zwergentakt_Tor_prepare(JNIEnv *env, jclass c, jobjectArray args) {
  int n = (*env)->GetArrayLength(env, args);
  static char **argv;
  static int argc;
  (void) c;
  for (int i = 0; i < argc; i++) free(argv[i]);
  free(argv);
  argc = n;
  argv = calloc(n + 1, sizeof(char *));
  for (int i = 0; i < n; i++) {
    jstring s = (*env)->GetObjectArrayElement(env, args, i);
    const char *t = (*env)->GetStringUTFChars(env, s, NULL);
    argv[i] = strdup(t);
    (*env)->ReleaseStringUTFChars(env, s, t);
    (*env)->DeleteLocalRef(env, s);
  }
  cfg = tor_main_configuration_new();
  if (!cfg || tor_main_configuration_set_command_line(cfg, argc, argv)) return -1;
  return (jint) tor_main_configuration_setup_control_socket(cfg);
}

/* Kehrt erst zurück, wenn Tor beendet ist. */
JNIEXPORT jint JNICALL Java_app_zwergentakt_Tor_run(JNIEnv *env, jclass c) {
  (void) env;
  (void) c;
  int r = tor_run_main(cfg);
  tor_main_configuration_free(cfg);
  cfg = NULL;
  return r;
}
