package android.app;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;

public class Application extends Context {
    public interface ActivityLifecycleCallbacks {
        void onActivityCreated(Activity a, Bundle state);

        void onActivityStarted(Activity a);

        void onActivityResumed(Activity a);

        void onActivityPaused(Activity a);

        void onActivityStopped(Activity a);

        void onActivitySaveInstanceState(Activity a, Bundle state);

        void onActivityDestroyed(Activity a);
    }

    public ActivityLifecycleCallbacks calls;

    public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks c) {
        calls = c;
    }

    public void onCreate() {}

    public void onConfigurationChanged(Configuration c) {}
}
