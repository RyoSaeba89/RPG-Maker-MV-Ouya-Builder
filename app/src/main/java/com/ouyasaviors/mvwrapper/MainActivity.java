package com.ouyasaviors.mvwrapper;

import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import org.xwalk.core.XWalkActivity;
import org.xwalk.core.XWalkPreferences;
import org.xwalk.core.XWalkView;

/**
 * RPG Maker MV on OUYA — thin Crosswalk (Chromium 53) shell that runs the
 * bundled MV web export from assets/www. Crosswalk provides the W3C Gamepad
 * API, WebGL and WebAudio that the OUYA's stock Android-4.1 WebView lacks.
 *
 * The per-game settings (name, package id, version) come from
 * /game.properties — you should not need to edit this file.
 */
public class MainActivity extends XWalkActivity {

    private XWalkView mXWalkView;
    private SoundBridge mSounds;
    private final Handler mHandler = new Handler();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        mSounds = new SoundBridge(getAssets(), "www");   // loads nothing until plugins/OuyaSoundPool.js asks
        // setContentView happens in onXWalkReady (runtime must be up first).
    }

    @Override
    protected void onXWalkReady() {
        // SurfaceView-backed view = best rendering perf on Tegra 3.
        XWalkPreferences.setValue(XWalkPreferences.ANIMATABLE_XWALK_VIEW, false);
        // chrome://inspect over adb — only in debug builds.
        XWalkPreferences.setValue(XWalkPreferences.REMOTE_DEBUGGING, BuildConfig.DEBUG);

        mXWalkView = new XWalkView(this, this);
        mXWalkView.addJavascriptInterface(mSounds, "OuyaAudio");
        setContentView(mXWalkView);
        hideSystemUi();
        mXWalkView.load("file:///android_asset/www/index.html", null);
    }

    /**
     * OUYA Menu button (short press) = Escape = MV's "menu / cancel". The OUYA delivers the Menu press as a
     * down+up pair at release time; MV samples keys once per frame and would miss a key released at once,
     * so Escape is held for 100 ms.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_MENU || mXWalkView == null) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_UP) {
            super.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE));
            mHandler.postDelayed(new Runnable() {
                public void run() {
                    MainActivity.super.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE));
                }
            }, 100);
        }
        return true;
    }

    private void hideSystemUi() {
        mXWalkView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onResume() {
        super.onResume();
        mSounds.resume();
        if (mXWalkView != null) {
            mXWalkView.resumeTimers();
            mXWalkView.onShow();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        mSounds.pause();
        if (mXWalkView != null) {
            mXWalkView.pauseTimers();
            mXWalkView.onHide();
        }
    }

    @Override
    public void onDestroy() {
        mSounds.release();
        if (mXWalkView != null) {
            mXWalkView.onDestroy();
        }
        super.onDestroy();
    }
}
