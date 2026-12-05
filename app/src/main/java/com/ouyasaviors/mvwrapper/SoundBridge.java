package com.ouyasaviors.mvwrapper;

import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.SoundPool;
import android.util.Log;

import org.xwalk.core.JavascriptInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Native sound effects for the page: window.OuyaAudio, used by plugins/OuyaSoundPool.js (opt-in; nothing is
 * loaded until the plugin calls preload()). Sounds are decoded once by Android instead of by WebAudio in the
 * Crosswalk renderer. Short sounds go to SoundPool; on the OUYA (Android 4.1) SoundPool's 1 MB decode cache
 * overflows on anything longer than ~2 s whatever the format ("AudioCache: Heap size overflow", then the sound
 * is silent although its load "succeeded"), so longer ones are decoded with MediaCodec and streamed through
 * their own AudioTrack on each play. Keys are asset paths under www without extension: "audio/se/Cursor1".
 */
class SoundBridge implements SoundPool.OnLoadCompleteListener {
    private static final String TAG = "OuyaAudio";
    private static final long MAX_US = 1900000;              // SoundPool limit on the OUYA, see above
    private static final long MAX_CLIP_BYTES = 4L << 20;     // one long sound, decoded (~23 s mono 44.1 kHz)
    private static final long MAX_CLIPS_TOTAL = 24L << 20;   // all long sounds together (Java heap)

    private final AssetManager assets;
    private final String root;
    private final SoundPool pool = new SoundPool(12, AudioManager.STREAM_MUSIC, 0);
    private final Map<Integer, String> loading = new HashMap<Integer, String>();
    private final Map<String, Integer> ready = new ConcurrentHashMap<String, Integer>();
    private final Map<String, Clip> clips = new ConcurrentHashMap<String, Clip>();
    private final Map<Integer, Voice> voices = new ConcurrentHashMap<Integer, Voice>();
    private final AtomicInteger nextVoice = new AtomicInteger();   // voice ids are < 0, SoundPool's are > 0
    private final ExecutorService players = Executors.newCachedThreadPool();
    private long clipBytes;
    private boolean started;

    SoundBridge(AssetManager assets, String root) {
        this.assets = assets;
        this.root = root;
        pool.setOnLoadCompleteListener(this);
    }

    /** Loads every .ogg/.m4a under assets/root/dir in the background (once per dir). */
    @JavascriptInterface
    public synchronized void preload(final String dir) {
        if (started) return;
        started = true;
        new Thread(new Runnable() {
            public void run() {
                walk(dir);
                Log.i(TAG, loading.size() + " sounds queued for SoundPool, " + clips.size()
                        + " longer ones decoded for AudioTrack (" + clipBytes / 1024 + " KB)");
            }
        }, "SoundBridge").start();
    }

    private void walk(String dir) {
        String[] names;
        try { names = assets.list(root + "/" + dir); } catch (IOException e) { return; }
        for (String n : names) {
            String rel = dir + "/" + n;
            int dot = n.lastIndexOf('.');
            String ext = dot < 0 ? "" : n.substring(dot);
            if (!ext.equals(".ogg") && !ext.equals(".m4a")) {
                if (dot < 0) walk(rel);   // sub-folder (encrypted .rpgmvo files stay with WebAudio)
                continue;
            }
            String key = rel.substring(0, rel.length() - ext.length());
            if (ready.containsKey(key) || clips.containsKey(key) || loading.containsValue(key)) continue; // .ogg and .m4a twins
            try {
                AssetFileDescriptor fd = assets.openFd(root + "/" + rel);
                if (durationUs(fd) <= MAX_US) {
                    synchronized (loading) { loading.put(pool.load(fd, 1), key); }
                } else if (clipBytes < MAX_CLIPS_TOTAL) {
                    Clip c = decode(fd);
                    if (c != null) { clips.put(key, c); clipBytes += c.pcm.length; }
                    else Log.w(TAG, "cannot decode " + rel + " (left to WebAudio)");
                }
                fd.close();
            } catch (IOException e) {
                Log.w(TAG, "cannot open " + rel + " (" + e + ")");   // e.g. compressed asset: left to WebAudio
            }
        }
    }

    private static long durationUs(AssetFileDescriptor fd) {
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            MediaFormat f = ex.getTrackFormat(0);
            return f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : Long.MAX_VALUE;
        } catch (Exception e) {
            return Long.MAX_VALUE;
        } finally {
            ex.release();
        }
    }

    /** Whole file to 16-bit PCM with MediaCodec (API 16); null on failure or if too big. */
    private static Clip decode(AssetFileDescriptor fd) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            MediaFormat f = ex.getTrackFormat(0);
            ex.selectTrack(0);
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            int rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            ByteBuffer[] in = codec.getInputBuffers(), out = codec.getOutputBuffers();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            ByteArrayOutputStream pcm = new ByteArrayOutputStream();
            boolean inEnd = false;
            for (int idle = 0; idle < 200; ) {
                if (!inEnd) {
                    int i = codec.dequeueInputBuffer(10000);
                    if (i >= 0) {
                        int n = ex.readSampleData(in[i], 0);
                        if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEnd = true; }
                        else { codec.queueInputBuffer(i, 0, n, ex.getSampleTime(), 0); ex.advance(); }
                    }
                }
                int o = codec.dequeueOutputBuffer(info, 10000);
                if (o >= 0) {
                    idle = 0;
                    byte[] b = new byte[info.size];
                    out[o].position(info.offset);
                    out[o].limit(info.offset + info.size);
                    out[o].get(b);
                    out[o].clear();
                    pcm.write(b, 0, b.length);
                    codec.releaseOutputBuffer(o, false);
                    if (pcm.size() > MAX_CLIP_BYTES) return null;
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                } else if (o == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    out = codec.getOutputBuffers();
                } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                } else {
                    idle++;   // guard against a decoder that never signals the end
                }
            }
            return pcm.size() > 0 && channels <= 2 ? new Clip(pcm.toByteArray(), rate, channels) : null;
        } catch (Exception e) {
            Log.w(TAG, "decode " + e);
            return null;
        } finally {
            if (codec != null) { try { codec.stop(); } catch (Exception e) { } codec.release(); }
            ex.release();
        }
    }

    @Override
    public void onLoadComplete(SoundPool p, int id, int status) {
        String key;
        synchronized (loading) { key = loading.get(id); }
        if (status == 0 && key != null) ready.put(key, id);
        else Log.w(TAG, "SoundPool load failed " + key + " status " + status);
    }

    /**
     * @param volume 0..1, pan -1..1, rate 0.5..2 (MV pitch / 100)
     * @return a stream id, or 0 if the sound is not loaded here (the plugin then falls back to WebAudio).
     */
    @JavascriptInterface
    public int play(String key, float volume, float pan, float rate) {
        float left = volume * Math.min(1f, 1f - pan), right = volume * Math.min(1f, 1f + pan);
        rate = Math.max(0.5f, Math.min(2f, rate));
        Integer id = ready.get(key);
        if (id != null) return pool.play(id, left, right, 1, 0, rate);
        Clip c = clips.get(key);
        if (c == null) return 0;
        Voice v = new Voice(-nextVoice.incrementAndGet(), c, left, right, rate);
        voices.put(v.id, v);
        players.execute(v);
        return v.id;
    }

    @JavascriptInterface
    public void stop(int stream) {
        if (stream > 0) { pool.stop(stream); return; }
        Voice v = voices.get(stream);
        if (v != null) v.stopped = true;
    }

    void pause() { pool.autoPause(); for (Voice v : voices.values()) v.stopped = true; }
    void resume() { pool.autoResume(); }
    void release() { pause(); players.shutdown(); pool.release(); }

    private static final class Clip {
        final byte[] pcm; final int rate, channels;
        Clip(byte[] pcm, int rate, int channels) { this.pcm = pcm; this.rate = rate; this.channels = channels; }
    }

    /** One play of a Clip: a small streaming AudioTrack fed from a pool thread (no shared-memory size limit). */
    private final class Voice implements Runnable {
        final int id; final Clip clip; final float left, right, rate;
        volatile boolean stopped;
        Voice(int id, Clip clip, float left, float right, float rate) {
            this.id = id; this.clip = clip; this.left = left; this.right = right; this.rate = rate;
        }

        public void run() {
            AudioTrack t = null;
            try {
                int cfg = clip.channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
                int chunk = AudioTrack.getMinBufferSize(clip.rate, cfg, AudioFormat.ENCODING_PCM_16BIT);
                t = new AudioTrack(AudioManager.STREAM_MUSIC, clip.rate, cfg, AudioFormat.ENCODING_PCM_16BIT, chunk, AudioTrack.MODE_STREAM);
                t.setStereoVolume(left, right);
                if (rate != 1f) t.setPlaybackRate(Math.round(clip.rate * rate));
                t.play();
                for (int o = 0; o < clip.pcm.length && !stopped; ) {
                    int n = t.write(clip.pcm, o, Math.min(chunk, clip.pcm.length - o));
                    if (n <= 0) { stopped = true; break; }
                    o += n;
                }
                if (!stopped) Thread.sleep((long) (1000L * chunk / (2 * clip.channels * clip.rate) / rate) + 50);  // let the last buffer play
                t.stop();
            } catch (Exception e) {
                Log.w(TAG, "voice " + e);
            } finally {
                if (t != null) t.release();
                voices.remove(id);
            }
        }
    }
}
