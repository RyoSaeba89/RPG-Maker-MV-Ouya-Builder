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

import org.json.JSONObject;
import org.xwalk.core.JavascriptInterface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * All the game's sound, played by Android instead of the browser: window.OuyaAudio, used by assets/ouya/OuyaAudio.js.
 * Short sound effects are decoded once into a SoundPool; everything else (music, ambience, jingles, long effects,
 * effects not loaded yet) is decoded while it plays by a Stream. Sounds are named by their path under www without
 * extension ("audio/se/Cursor1"). The page gives each play its own id; its calls only queue the work, because the
 * page waits for them and starting a sound takes Android 4.1 several milliseconds.
 */
class AudioEngine implements SoundPool.OnLoadCompleteListener {
    interface Listener { void onAudioEvent(String js); }

    private static final String TAG = "OuyaAudio";
    private static final String[] EXT = {".m4a", ".ogg", ".rpgmvm", ".rpgmvo"};
    // SoundPool on Android 4.1 decodes into 1 MB at most: a longer sound "loads" but is silent.
    private static final long MAX_US = 1900000;
    private static final long MAX_POOL_US = 240000000;   // all short effects together, about 20-40 MB decoded
    private static final int MAX_LONG_SE = 6;
    private static final int HEAD_MS = 500;              // start of each long effect, kept decoded: it plays at once

    private final AssetManager assets;
    private final File cache;
    private final Listener listener;
    private final SoundPool pool = new SoundPool(12, AudioManager.STREAM_MUSIC, 0);
    private final Map<Integer, String> loading = new HashMap<Integer, String>();
    private final Map<String, Integer> ready = new ConcurrentHashMap<String, Integer>();
    private final Map<Integer, Stream> streams = new ConcurrentHashMap<Integer, Stream>();
    private final Map<String, Head> heads = new ConcurrentHashMap<String, Head>();
    private final Map<Integer, Integer> poolIds = new LinkedHashMap<Integer, Integer>() {   // page id -> SoundPool's, commands thread only
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, Integer> e) { return size() > 64; }
    };
    private final ExecutorService commands = Executors.newSingleThreadExecutor();
    private final ExecutorService threads = Executors.newCachedThreadPool();
    private volatile boolean paused;
    private byte[] key;          // encrypted games only
    private boolean keyRead;

    AudioEngine(AssetManager assets, File cache, Listener listener) {
        this.assets = assets;
        this.cache = cache;
        this.listener = listener;
        pool.setOnLoadCompleteListener(this);
        threads.execute(new Runnable() { public void run() { preload("audio/se"); } });
    }

    //------------------------------------------------------------------ files

    private static final class Source {
        FileDescriptor fd; long start, length; AssetFileDescriptor asset; FileInputStream file;
        void close() {
            try { if (asset != null) asset.close(); if (file != null) file.close(); } catch (IOException e) { }
        }
    }

    private Source open(String name) throws Exception {
        for (String ext : EXT) {
            Source s = new Source();
            try {
                if (ext.startsWith(".rpgmv")) {
                    File f = decrypted(name, ext);
                    s.file = new FileInputStream(f);
                    s.fd = s.file.getFD();
                    s.length = f.length();
                } else {
                    s.asset = assets.openFd("www/" + name + ext);
                    s.fd = s.asset.getFileDescriptor();
                    s.start = s.asset.getStartOffset();
                    s.length = s.asset.getLength();
                }
                return s;
            } catch (IOException e) { /* try the next extension */ }
        }
        throw new IOException("no such sound: " + name);
    }

    /** MV encryption: a 16-byte header, then the file with its first 16 bytes XORed with the key. */
    private synchronized File decrypted(String name, String ext) throws Exception {
        InputStream in = assets.open("www/" + name + ext);
        try {
            File f = new File(cache, name.replace('/', '_') + ext);
            int total = in.available();
            if (f.length() == total - 16) return f;
            if (!keyRead) { key = readKey(); keyRead = true; }
            if (key == null) throw new IOException("no encryptionKey in System.json");
            byte[] buf = new byte[65536], head = new byte[32];
            for (int n = 0, r; n < 32; n += r) if ((r = in.read(head, n, 32 - n)) < 0) throw new IOException("too short: " + name);
            for (int i = 0; i < 16; i++) head[16 + i] ^= key[i];
            File tmp = new File(f.getPath() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(head, 16, 16);
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            } finally {
                out.close();
            }
            if (!tmp.renameTo(f)) throw new IOException("cannot write " + f);
            return f;
        } finally {
            in.close();
        }
    }

    private byte[] readKey() throws Exception {
        InputStream in = assets.open("www/data/System.json");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
        in.close();
        String hex = new JSONObject(b.toString("UTF-8")).optString("encryptionKey");
        if (hex.length() < 32) return null;
        byte[] k = new byte[16];
        for (int i = 0; i < 16; i++) k[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        return k;
    }

    //------------------------------------------------------------------ short effects

    private void preload(String dir) {
        String[] files;
        try { files = assets.list("www/" + dir); } catch (IOException e) { return; }
        JSONObject lengths = new JSONObject();
        long total = 0;
        for (String f : files) {
            int dot = f.lastIndexOf('.');
            if (dot < 0) continue;
            String name = dir + "/" + f.substring(0, dot);
            if (lengths.has(name)) continue;   // .ogg and .m4a twins
            Source s = null;
            try {
                s = open(name);
                long us = durationUs(s);
                lengths.put(name, us / 1000);
                if (us > MAX_US || total + us > MAX_POOL_US) {
                    Head h = new Stream(0, name, false, 0, 0, 0, 1).decodeHead();
                    if (h != null) heads.put(name, h);
                    continue;
                }
                total += us;
                synchronized (loading) { loading.put(pool.load(s.fd, s.start, s.length, 1), name); }
            } catch (Exception e) {
                Log.w(TAG, "cannot load " + name + ": " + e);
            } finally {
                if (s != null) s.close();
            }
        }
        Log.i(TAG, loading.size() + " of " + lengths.length() + " effects preloaded, " + total / 1000000 + " s");
        listener.onAudioEvent("lengths(" + lengths + ")");
    }

    private static long durationUs(Source s) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(s.fd, s.start, s.length);
            MediaFormat f = ex.getTrackFormat(0);
            return f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : Long.MAX_VALUE / 2;
        } finally {
            ex.release();
        }
    }

    @Override
    public void onLoadComplete(SoundPool p, int id, int status) {
        String name;
        synchronized (loading) { name = loading.get(id); }
        if (status == 0 && name != null) ready.put(name, id);
        else Log.w(TAG, "SoundPool cannot load " + name);
    }

    //------------------------------------------------------------------ called by the page

    /** volume 0..1, pan -1..1, pitch 1 = normal, offset in seconds. */
    @JavascriptInterface
    public void play(final int id, final String name, final boolean loop, final double offset,
                     final double volume, final double pan, final double pitch) {
        commands.execute(new Runnable() { public void run() {
            Integer sound = loop || offset > 0 ? null : ready.get(name);
            if (sound != null) {
                int pid = pool.play(sound, left(volume, pan), right(volume, pan), 1, 0, poolRate(pitch));
                if (pid != 0) { poolIds.put(id, pid); return; }
            }
            if (name.startsWith("audio/se/")) limitLongEffects();
            Stream s = new Stream(id, name, loop, offset, volume, pan, pitch);
            streams.put(id, s);
            threads.execute(s);
        } });
    }

    private void limitLongEffects() {
        int count = 0;
        Stream oldest = null;
        for (Stream s : streams.values()) {
            if (s.stopped || !s.name.startsWith("audio/se/")) continue;
            count++;
            if (oldest == null || s.id < oldest.id) oldest = s;
        }
        if (count >= MAX_LONG_SE) oldest.halt();
    }

    @JavascriptInterface
    public void update(final int id, final double volume, final double pan, final double pitch) {
        commands.execute(new Runnable() { public void run() {
            Integer pid = poolIds.get(id);
            if (pid != null) {
                pool.setVolume(pid, left(volume, pan), right(volume, pan));
                pool.setRate(pid, poolRate(pitch));
            }
            Stream s = streams.get(id);
            if (s != null) { s.volume = volume; s.pan = pan; s.pitch = pitch; }
        } });
    }

    /** Fades from silence to the sound's volume (in) or back (out). Music, ambience and long effects only. */
    @JavascriptInterface
    public void fade(final int id, final boolean in, final double seconds) {
        commands.execute(new Runnable() { public void run() {
            Stream s = streams.get(id);
            if (s != null) s.fade(in, seconds);
        } });
    }

    @JavascriptInterface
    public void stop(final int id) {
        commands.execute(new Runnable() { public void run() {
            Integer pid = poolIds.remove(id);
            if (pid != null) pool.stop(pid);
            Stream s = streams.get(id);
            if (s != null) s.halt();
        } });
    }

    /** Seconds from the start of the file, for MV's "resume the music where it was". */
    @JavascriptInterface
    public double position(int id) {
        Stream s = streams.get(id);
        return s == null ? 0 : s.position();
    }

    private static float poolRate(double pitch) { return (float) Math.max(0.5, Math.min(2, pitch)); }

    //------------------------------------------------------------------ activity

    void pause() { paused = true; pool.autoPause(); for (Stream s : streams.values()) s.setPaused(true); }
    void resume() { paused = false; pool.autoResume(); for (Stream s : streams.values()) s.setPaused(false); }
    void release() { for (Stream s : streams.values()) s.halt(); commands.shutdown(); threads.shutdown(); pool.release(); }

    private static float left(double volume, double pan) { return (float) (volume * Math.min(1, 1 - pan)); }
    private static float right(double volume, double pan) { return (float) (volume * Math.min(1, 1 + pan)); }

    //------------------------------------------------------------------ loop points

    /** LOOPSTART / LOOPLENGTH in samples, from the Vorbis comments or the MP4 tags; {0, 0} if there are none. */
    static long[] loopTags(FileInputStream in, long start, long length) throws IOException {
        java.nio.channels.FileChannel ch = in.getChannel();
        byte[] head = read(ch, start, (int) Math.min(65536, length));
        if (head.length > 4 && head[0] == 'O' && head[1] == 'g') return new long[] {tag(head, "LOOPSTART"), tag(head, "LOOPLENGTH")};
        for (long pos = 0; pos + 8 <= length; ) {
            ByteBuffer b = ByteBuffer.wrap(read(ch, start + pos, 8));
            if (b.capacity() < 8) break;
            long size = b.getInt() & 0xffffffffL;
            if (b.getInt() == 0x6d6f6f76) {   // moov
                byte[] moov = read(ch, start + pos, (int) Math.min(Math.min(size, length - pos), 4 << 20));
                return new long[] {tag(moov, "LOOPSTART"), tag(moov, "LOOPLENGTH")};
            }
            if (size < 8) break;
            pos += size;
        }
        return new long[] {0, 0};
    }

    private static byte[] read(java.nio.channels.FileChannel ch, long pos, int n) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(n);
        while (b.hasRemaining() && ch.read(b, pos + b.position()) > 0) { }
        return java.util.Arrays.copyOf(b.array(), b.position());
    }

    private static long tag(byte[] data, String name) {
        for (int i = 0; i + name.length() < data.length; i++) {
            int k = 0;
            while (k < name.length() && data[i + k] == name.charAt(k)) k++;
            if (k < name.length()) continue;
            int p = i + k, end = Math.min(data.length, p + 24);
            while (p < end && (data[p] < '0' || data[p] > '9')) p++;
            long v = 0;
            for (; p < data.length && data[p] >= '0' && data[p] <= '9'; p++) v = v * 10 + data[p] - '0';
            return v;
        }
        return 0;
    }

    //------------------------------------------------------------------ one sound decoded while it plays

    private static final class Head {
        final byte[] pcm; final int rate, channels;
        Head(byte[] pcm, int rate, int channels) { this.pcm = pcm; this.rate = rate; this.channels = channels; }
    }

    private final class Stream implements Runnable {
        final int id; final String name; final boolean loop; final double offset;
        volatile double volume, pan, pitch;
        volatile boolean stopped;
        private long fadeStart, fadeMs;           // guarded by this
        private boolean fadeIn, fading;
        private AudioTrack track;                 // guarded by this, null when not playing
        private int rate;
        private long loopStart, loopEnd;          // frames; loopEnd 0 = end of the file
        private long written, sourceEnd, lastFrame;
        private boolean wrapped;
        private ByteArrayOutputStream capture;    // decodeHead: collects the sound instead of playing it
        private int channels;

        Stream(int id, String name, boolean loop, double offset, double volume, double pan, double pitch) {
            this.id = id; this.name = name; this.loop = loop; this.offset = Math.max(0, offset);
            this.volume = volume; this.pan = pan; this.pitch = pitch;
        }

        synchronized void fade(boolean in, double seconds) {
            fading = true; fadeIn = in; fadeMs = Math.max(1, (long) (seconds * 1000)); fadeStart = System.nanoTime() / 1000000;
            applyVolume();
        }

        synchronized void halt() {
            stopped = true;
            if (track != null) track.setStereoVolume(0, 0);
        }

        synchronized void setPaused(boolean p) {
            if (track == null) return;
            if (p) track.pause(); else track.play();
        }

        synchronized double position() {
            if (track == null || rate == 0) return offset;
            long p = sourceEnd - (written - (track.getPlaybackHeadPosition() & 0xffffffffL));
            if (wrapped && p < loopStart) p += (loopEnd > 0 ? loopEnd : lastFrame) - loopStart;
            return Math.max(0, p) / (double) rate;
        }

        private synchronized void applyVolume() {
            if (track == null || stopped) return;
            double v = volume;
            if (fading) {
                double k = Math.min(1, (System.nanoTime() / 1000000 - fadeStart) / (double) fadeMs);
                v *= fadeIn ? k : 1 - k;
                if (k >= 1 && fadeIn) fading = false;
                if (k >= 1 && !fadeIn && loop) stopped = true;   // silent for good: stop decoding
            }
            track.setStereoVolume(left(v, pan), right(v, pan));
            int hz = (int) Math.round(rate * Math.max(0.1, pitch));
            if (track.getPlaybackRate() != hz) track.setPlaybackRate(hz);
        }

        public void run() {
            MediaExtractor ex = new MediaExtractor();
            MediaCodec codec = null;
            Source src = null;
            try {
                src = open(name);
                ex.setDataSource(src.fd, src.start, src.length);
                MediaFormat f = ex.getTrackFormat(0);
                ex.selectTrack(0);
                Head head = capture != null || loop || offset > 0 ? null : heads.get(name);
                if (head != null) {
                    rate = head.rate;
                    channels = head.channels;
                    createTrack();
                    write(head.pcm, Math.min(head.pcm.length, bufferSize()), 2 * channels, 0);
                } else {
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                }
                if (loop) {
                    Source t = open(name);
                    FileInputStream in = new FileInputStream(t.fd);
                    long[] tags = loopTags(in, t.start, t.length);
                    t.close();
                    if (tags[1] > 0) { loopStart = tags[0]; loopEnd = tags[0] + tags[1]; }
                }
                codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
                codec.configure(f, null, null, 0);
                codec.start();
                long skip = Math.round(offset * rate);
                if (head != null) {
                    int done = Math.min(head.pcm.length, bufferSize()), frame = 2 * channels;
                    write(java.util.Arrays.copyOfRange(head.pcm, done, head.pcm.length), head.pcm.length - done, frame, done / frame);
                    skip = head.pcm.length / frame;
                }
                decode(ex, codec, skip);
            } catch (Exception e) {
                Log.w(TAG, name + ": " + e);
            } finally {
                if (codec != null) { try { codec.stop(); } catch (Exception e) { } codec.release(); }
                ex.release();
                if (src != null) src.close();
                synchronized (this) {
                    if (track != null) { track.release(); track = null; }
                }
                boolean natural = !stopped;
                stopped = true;
                streams.remove(id);
                if (natural && capture == null) listener.onAudioEvent("ended(" + id + ")");
            }
        }

        private void decode(MediaExtractor ex, MediaCodec codec, long skipTo) throws Exception {
            ByteBuffer[] in = codec.getInputBuffers(), out = codec.getOutputBuffers();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long last = -1;
            if (loopEnd > 0 && skipTo >= loopEnd) skipTo = loopStart;
            if (skipTo > 0) ex.seekTo(skipTo * 1000000 / rate, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            byte[] pcm = new byte[0];
            boolean inputEnd = false;
            int idle = 0;
            while (!stopped && idle < 400) {
                int i = inputEnd ? -1 : codec.dequeueInputBuffer(5000);
                if (i >= 0) {
                    int n = ex.readSampleData(in[i], 0);
                    if (loop && (n < 0 || loopEnd > 0 && ex.getSampleTime() * rate / 1000000 >= loopEnd)) {
                        ex.seekTo(loopStart * 1000000 / rate, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                        n = ex.readSampleData(in[i], 0);
                    }
                    if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEnd = true; }
                    else { codec.queueInputBuffer(i, 0, n, ex.getSampleTime(), 0); ex.advance(); }
                }
                int o = codec.dequeueOutputBuffer(info, 5000);
                if (o >= 0) {
                    idle = 0;
                    if (track == null && capture == null) createTrack();
                    int frames = info.size / (2 * channels);
                    long first = Math.round(info.presentationTimeUs * (double) rate / 1000000);
                    if (first < last) { lastFrame = last; skipTo = loopStart; wrapped = true; }   // the file started again
                    int from = (int) Math.max(0, Math.min(frames, skipTo - first));
                    int to = (int) (loop && loopEnd > 0 ? Math.max(0, Math.min(frames, loopEnd - first)) : frames);
                    if (frames > 0) last = first + frames - 1;
                    if (to > from) {
                        int size = (to - from) * 2 * channels;
                        if (pcm.length < size) pcm = new byte[size];
                        out[o].position(info.offset + from * 2 * channels);
                        out[o].get(pcm, 0, size);
                        skipTo = 0;
                    }
                    out[o].clear();
                    boolean end = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    codec.releaseOutputBuffer(o, false);
                    if (to > from) write(pcm, (to - from) * 2 * channels, 2 * channels, first + from);
                    if (end) break;
                } else if (o == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    out = codec.getOutputBuffers();
                } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat f = codec.getOutputFormat();
                    if (track == null) {
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        int real = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);   // twice the announced one for HE-AAC
                        skipTo = skipTo * real / rate;
                        rate = real;
                    }
                } else {
                    idle++;   // guard against a decoder that never signals the end
                }
            }
            drain();
        }

        private int bufferSize() {   // Android 4.1 starts a track when its buffer is full
            int cfg = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
            return Math.max(AudioTrack.getMinBufferSize(rate, cfg, AudioFormat.ENCODING_PCM_16BIT), rate / 10 * 2 * channels);
        }

        private synchronized void createTrack() {
            int cfg = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
            track = new AudioTrack(AudioManager.STREAM_MUSIC, rate, cfg, AudioFormat.ENCODING_PCM_16BIT, bufferSize(), AudioTrack.MODE_STREAM);
            applyVolume();
            if (!paused) track.play();
        }

        /** The first HEAD_MS of the sound, or null. */
        Head decodeHead() {
            capture = new ByteArrayOutputStream();
            run();
            return capture.size() == 0 ? null : new Head(capture.toByteArray(), rate, channels);
        }

        private void write(byte[] pcm, int size, int frame, long first) throws InterruptedException {
            if (capture != null) {
                int room = rate * HEAD_MS / 1000 * frame - capture.size();
                capture.write(pcm, 0, Math.min(size, room));
                if (size >= room) stopped = true;
                return;
            }
            int chunk = rate / 50 * frame;   // 20 ms: volume and stop react at this pace
            for (int o = 0; o < size && !stopped; ) {
                applyVolume();
                int n = paused ? 0 : track.write(pcm, o, Math.min(chunk, size - o));
                if (n < 0) throw new IllegalStateException("AudioTrack " + n);
                if (n == 0) { Thread.sleep(20); continue; }
                o += n;
                synchronized (this) { written += n / frame; sourceEnd = first + o / frame; }
            }
        }

        /** Lets the end of the sound come out. */
        private void drain() throws InterruptedException {
            if (track == null || stopped) return;
            long left = written - (track.getPlaybackHeadPosition() & 0xffffffffL);
            synchronized (this) { track.stop(); }   // plays what is buffered, even less than a full buffer
            long end = System.nanoTime() + (long) (left * 1e9 / (rate * Math.max(0.1, pitch))) + 60000000L;
            while (!stopped && System.nanoTime() < end) { applyVolume(); Thread.sleep(10); }
        }
    }
}
