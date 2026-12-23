package com.ouyasaviors.mvwrapper;

import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import org.xwalk.core.JavascriptInterface;
import org.xwalk.core.XWalkActivity;
import org.xwalk.core.XWalkPreferences;
import org.xwalk.core.XWalkView;

/**
 * RPG Maker MV on OUYA — thin Crosswalk (Chromium 53) shell that runs the
 * bundled MV web export from assets/www. Crosswalk provides the W3C Gamepad
 * API and WebGL that the OUYA's stock Android-4.1 WebView lacks.
 *
 * The per-game settings (name, package id, version) come from
 * /game.properties — you should not need to edit this file.
 */
public class MainActivity extends XWalkActivity {
    // Must be loaded before Crosswalk, which then finds it under this name (see patchXwalk in build.gradle).
    static { System.loadLibrary("GLESxw"); }

    private XWalkView mXWalkView;
    private AudioEngine mAudio;
    private final Handler mHandler = new Handler();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // setContentView happens in onXWalkReady (runtime must be up first).
    }

    @Override
    protected void onXWalkReady() {
        // SurfaceView-backed view = best rendering perf on Tegra 3.
        XWalkPreferences.setValue(XWalkPreferences.ANIMATABLE_XWALK_VIEW, false);
        // chrome://inspect over adb — only in debug builds.
        XWalkPreferences.setValue(XWalkPreferences.REMOTE_DEBUGGING, BuildConfig.DEBUG);

        mXWalkView = new XWalkView(this, this);
        mXWalkView.getSettings().setMediaPlaybackRequiresUserGesture(false);   // sound without touching the touchpad
        mAudio = new AudioEngine(getAssets(), getCacheDir(), new AudioEngine.Listener() {
            public void onAudioEvent(final String js) {
                mHandler.post(new Runnable() {
                    public void run() {
                        if (mXWalkView != null) mXWalkView.evaluateJavascript("window.OuyaAudioEvents&&OuyaAudioEvents." + js, null);
                    }
                });
            }
        });
        mXWalkView.addJavascriptInterface(mAudio, "OuyaAudio");
        mXWalkView.addJavascriptInterface(new Display(), "OuyaDisplay");
        setContentView(mXWalkView);
        hideSystemUi();
        String query = BuildConfig.DEBUG ? getIntent().getStringExtra("q") : null;   // MV options, for tests
        mXWalkView.load("file:///android_asset/www/index.html" + (query == null ? "" : "?" + query), null);
        mXWalkView.requestFocus();   // the pad works at once, no click needed
    }

    /** Lets the page draw on a surface of the game's size; the display hardware enlarges it for free. */
    private final class Display {
        @JavascriptInterface
        public int width() { return mXWalkView.getWidth(); }

        @JavascriptInterface
        public int height() { return mXWalkView.getHeight(); }

        @JavascriptInterface
        public void setSurface(final int width, final int height) {
            mHandler.post(new Runnable() {
                public void run() {
                    SurfaceView s = find(mXWalkView);
                    Log.i("OuyaDisplay", "surface " + width + "x" + height + (s == null ? ": no SurfaceView" : ""));
                    if (s != null) s.getHolder().setFixedSize(width, height);
                }
            });
        }

        private SurfaceView find(View v) {
            if (v instanceof SurfaceView) return (SurfaceView) v;
            if (v instanceof ViewGroup) {
                for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                    SurfaceView s = find(((ViewGroup) v).getChildAt(i));
                    if (s != null) return s;
                }
            }
            return null;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && mXWalkView != null) mXWalkView.requestFocus();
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
        if (mXWalkView != null) {
            mAudio.resume();
            mXWalkView.resumeTimers();
            mXWalkView.onShow();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mXWalkView != null) {
            mAudio.pause();
            mXWalkView.pauseTimers();
            mXWalkView.onHide();
        }
    }

    @Override
    public void onDestroy() {
        if (mXWalkView != null) {
            mAudio.release();
            mXWalkView.onDestroy();
        }
        super.onDestroy();
    }
}
