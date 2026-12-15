package com.samuraiflash.juego;

import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.WindowManager;
import androidx.activity.EdgeToEdge;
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
        // Android 15+: dibuja de borde a borde (lo pide Play). Va DESPUÉS de super.onCreate:
        // antes, la ventana se armaba con el tema de arranque y salía una barra de título arriba.
        EdgeToEdge.enable(this);
        // la música del juego empieza apenas abre, sin esperar un toque
        try { getBridge().getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false); } catch (Exception e) {}
        // el texto del juego no se agranda con el tamaño de letra del teléfono (si no, los menús no caben)
        try { getBridge().getWebView().getSettings().setTextZoom(100); } catch (Exception e) {}
        // la pantalla no se apaga durante el duelo
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();
        pedirMaxHz();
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

    // pide la frecuencia más alta de la pantalla (90/120 Hz) con la misma resolución:
    // el juego limita a 60 cuadros salvo que se active "120 HZ" en Ajustes
    private void pedirMaxHz() {
        try {
            if (Build.VERSION.SDK_INT < 23) return;
            Display d = Build.VERSION.SDK_INT >= 30 ? getDisplay() : getWindowManager().getDefaultDisplay();
            if (d == null) return;
            Display.Mode cur = d.getMode(), best = cur;
            for (Display.Mode m : d.getSupportedModes()) {
                if (m.getPhysicalWidth() == cur.getPhysicalWidth() && m.getPhysicalHeight() == cur.getPhysicalHeight()
                        && m.getRefreshRate() > best.getRefreshRate()) best = m;
            }
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.preferredDisplayModeId = best.getModeId();
            getWindow().setAttributes(lp);
        } catch (Exception e) {}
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
