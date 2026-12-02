package com.samuraiflash.juego;

import android.os.Bundle;
import android.view.WindowManager;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.appupdate.AppUpdateOptions;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.UpdateAvailability;

public class MainActivity extends BridgeActivity {
    private AppUpdateManager upd;
    private static final int REQ_UPD = 7301;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(VozPlugin.class);
        registerPlugin(CompraPlugin.class);
        registerPlugin(ActualizarPlugin.class);
        super.onCreate(savedInstanceState);
        // la música del juego empieza apenas abre, sin esperar un toque
        try { getBridge().getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false); } catch (Exception e) {}
        // el texto del juego no se agranda con el tamaño de letra del teléfono (si no, los menús no caben)
        try { getBridge().getWebView().getSettings().setTextZoom(100); } catch (Exception e) {}
        // la pantalla no se apaga durante el duelo
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();
        checkPlayUpdate(false);
    }

    @Override
    public void onResume() {
        super.onResume();
        checkPlayUpdate(true);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    // pantalla completa: oculta la barra de estado y la de navegación
    private void hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.hide(WindowInsetsCompat.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    // Google Play: si hay una versión nueva, la descarga e instala desde el juego (pantalla de Play)
    // En la APK descargada de la web Play responde que no hay actualización y no pasa nada.
    private void checkPlayUpdate(boolean onlyResume) {
        try {
            if (upd == null) upd = AppUpdateManagerFactory.create(this);
            upd.getAppUpdateInfo().addOnSuccessListener(info -> {
                try {
                    int av = info.updateAvailability();
                    boolean go = onlyResume
                        ? av == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                        : av == UpdateAvailability.UPDATE_AVAILABLE;
                    if (go && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                        upd.startUpdateFlowForResult(info, this, AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(), REQ_UPD);
                    }
                } catch (Exception e) {}
            });
        } catch (Exception e) {}
    }
}
