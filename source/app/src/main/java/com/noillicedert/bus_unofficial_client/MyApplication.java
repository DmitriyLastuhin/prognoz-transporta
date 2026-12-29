package com.noillicedert.bus_unofficial_client;

import android.app.Application;
import android.content.Context;
import java.io.File;
import androidx.appcompat.app.AppCompatDelegate;
import com.noillicedert.bus_unofficial_client.utils.HtmlHelper;
import io.reactivex.functions.Consumer;
import io.reactivex.plugins.RxJavaPlugins;
import org.osmdroid.config.WamStorage;
/* loaded from: classes.dex */
public class MyApplication extends Application {
    @android.annotation.SuppressLint("StaticFieldLeak")
    public static Context WAM_CTX;

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$onCreate$0(Throwable th) throws Exception {
        if (wamIsUndeliverable(th)) {
            return;
        }
        WamDebug.toast(WAM_CTX, WamDebug.describe(th));
    }

    private static boolean wamIsUndeliverable(Throwable th) {
        return th.getClass().getName().endsWith("UndeliverableException");
    }

    @Override // android.app.Application
    public void onCreate() {
        super.onCreate();
        WAM_CTX = this;
        try {
            HtmlHelper.install(this);
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
        try {
            WamLegacyLicenseCleanup.run(this);
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
        try {
            WamDebug.install(this);
        } catch (Exception | LinkageError th) { android.util.Log.w("Wam", "suppressed exception", th); }
        try {
            WamA11y.install(this);
        } catch (Exception | LinkageError th2) { android.util.Log.w("Wam", "suppressed exception", th2); }
        try {
            WamScreenFit.install(this);
        } catch (Exception | LinkageError th4) { android.util.Log.w("Wam", "suppressed exception", th4); }
        try {
            WamOrientation.install(this);
        } catch (Exception | LinkageError th7) { android.util.Log.w("Wam", "suppressed exception", th7); }
        try {
            WamInsets.install(this);
        } catch (Exception | LinkageError th5) { android.util.Log.w("Wam", "suppressed exception", th5); }
        WamTabs.install(this);
        WamUpdater.install(this);
        try {
            WamStorage.apply(this);
        } catch (Exception | LinkageError th3) { android.util.Log.w("Wam", "suppressed exception", th3); }
        RxJavaPlugins.setErrorHandler(new Consumer() { // from class: com.noillicedert.bus_unofficial_client.-$$Lambda$MyApplication$yXqfZD2XFymYYGXHPqffmcbdeig
            @Override // io.reactivex.functions.Consumer
            public final void accept(Object obj) throws Exception {
                MyApplication.lambda$onCreate$0((Throwable) obj);
            }
        });
        WamSettings.applyDefaultThemeOnce(this);
        AppCompatDelegate.setDefaultNightMode(WamSettings.themeMode(this));
        try {
            WamRoutesScheduler.schedule(this);
        } catch (Exception | LinkageError th6) { android.util.Log.w("Wam", "suppressed exception", th6); }
    }
}
