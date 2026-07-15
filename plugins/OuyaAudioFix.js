/*:
 * @plugindesc (v3.0) OUYA / old-Android audio stability & performance fix.
 * @author ryo / Ouya Saviors
 *
 * @param Force OGG
 * @desc Force .ogg audio even on Android (Crosswalk decodes Vorbis fine).
 * Lets you delete every .m4a duplicate from audio/. YES/NO
 * @default YES
 *
 * @param HTML5 BGM
 * @desc Stream BGM through HTML5 Audio instead of decoding the whole
 * file into RAM. YES/NO
 * @default YES
 *
 * @param Max Concurrent SE
 * @desc Maximum simultaneous sound effects. Beyond this the oldest
 * playing SE is cut.
 * @default 6
 *
 * @param SE Cache Size
 * @desc How many decoded sound effects to keep in RAM (LRU). Cached SEs
 * replay instantly with zero CPU decode cost.
 * @default 24
 *
 * @help
 * Replaces OuyaAudioFix v2 (and the old ForceHTML5Audio.js).
 *
 * WHAT IT FIXES
 *
 * 1. "SEs go mute until the game is restarted"
 *    - The core engine fades the WebAudio MASTER gain to 0 whenever the
 *      page reports itself hidden (visibilitychange). On the OUYA the
 *      touchpad / focus stealing can leave that gain stuck at 0: every
 *      SE/ME/BGS is silent while the BGM (HTML5 Audio) keeps playing.
 *      This plugin disables that mute-on-hide fade and runs a watchdog
 *      that resumes a suspended AudioContext and snaps the master gain
 *      back to its nominal value if it ever drifts.
 *    - The core engine also ignores ALL audio decode errors
 *      (decodeAudioData has no error callback): under memory pressure
 *      SEs silently stop playing forever. This plugin adds the error
 *      callback and retries the decode once.
 *
 * 2. "SEs get cut off in the middle"
 *    - The core engine stops each SE with a setTimeout computed once at
 *      start time; when the audio hardware falls behind (frequent on the
 *      Tegra 3), the timer fires early and truncates the sound. This
 *      plugin uses the native 'onended' event instead.
 *
 * 3. Performance / RAM
 *    - The core engine re-downloads and re-decodes the OGG of every SE
 *      on EVERY play. This plugin keeps an LRU cache of decoded SEs:
 *      repeat plays are instant and allocation-free.
 *    - BGM is streamed via HTML5 Audio instead of being decoded fully
 *      into RAM (a 3-minute stereo BGM is ~60 MB of decoded PCM!).
 *    - The stereo panner node is skipped when a sound has no pan (the
 *      vast majority), removing one audio node per SE.
 *    - Audio nodes are explicitly disconnected when removed (the v2
 *      memory-leak fix).
 *    - Simultaneous SEs are capped (default 6) and the same SE triggered
 *      twice in the same frame plays only once.
 *
 * NOTES
 *    - Works with the stock MV 1.5.x / 1.6.x core scripts.
 *    - Keep AudioUnlockScreen.js at the TOP of the plugin list; this
 *      plugin can go anywhere below it.
 *    - With "Force OGG" ON you can delete every .m4a file from your
 *      deployment's audio/ folders and halve its audio size.
 */

(function() {

    var params = PluginManager.parameters('OuyaAudioFix');
    var forceOgg = String(params['Force OGG'] || 'YES').toUpperCase() !== 'NO';
    var html5Bgm = String(params['HTML5 BGM'] || 'YES').toUpperCase() !== 'NO';
    var maxSe = Math.max(1, Number(params['Max Concurrent SE'] || 6));
    var seCacheSize = Math.max(0, Number(params['SE Cache Size'] || 24));

    //=========================================================================
    // 1. Codec / streaming policy
    //=========================================================================

    if (forceOgg) {
        AudioManager.audioFileExt = function() {
            return '.ogg';
        };
    }

    AudioManager.shouldUseHtml5Audio = function() {
        return html5Bgm;
    };

    //=========================================================================
    // 2. Kill the mute-on-hide master fade (leaves the master gain stuck
    //    at 0 after OUYA touchpad focus loss -> "all SEs mute until relaunch")
    //=========================================================================

    WebAudio._shouldMuteOnHide = function() {
        return false;
    };
    if (typeof Html5Audio !== 'undefined' && Html5Audio._shouldMuteOnHide) {
        Html5Audio._shouldMuteOnHide = function() {
            return false;
        };
    }

    //=========================================================================
    // 3. Watchdog: resume a suspended context, un-stick the master gain
    //=========================================================================

    setInterval(function() {
        try {
            var ctx = WebAudio._context;
            if (!ctx) return;
            if ((ctx.state === 'suspended' || ctx.state === 'interrupted') &&
                    typeof ctx.resume === 'function') {
                ctx.resume();
            }
            var master = WebAudio._masterGainNode;
            var target = (typeof WebAudio._masterVolume === 'number') ? WebAudio._masterVolume : 1;
            // With mute-on-hide disabled nothing should ever ramp the master
            // gain, so any drift means it got stuck: snap it back.
            if (master && Math.abs(master.gain.value - target) > 0.001) {
                master.gain.cancelScheduledValues(ctx.currentTime);
                master.gain.setValueAtTime(target, ctx.currentTime);
            }
        } catch (e) {
            // never let the watchdog kill the game loop
        }
    }, 3000);

    //=========================================================================
    // 4. LRU cache of decoded SE buffers (no re-download / re-decode per play)
    //=========================================================================

    var seCache = {};     // url -> {buffer, totalTime, loopStart, loopLength}
    var seCacheOrder = []; // LRU, most recently used last

    function isSeUrl(url) {
        return !!url && url.indexOf('/se/') >= 0;
    }

    function cacheGet(url) {
        var entry = seCache[url];
        if (entry) {
            var i = seCacheOrder.indexOf(url);
            if (i >= 0) seCacheOrder.splice(i, 1);
            seCacheOrder.push(url);
        }
        return entry;
    }

    function cacheStore(url, webAudio) {
        if (seCacheSize <= 0 || !isSeUrl(url) || seCache[url]) return;
        seCache[url] = {
            buffer: webAudio._buffer,
            totalTime: webAudio._totalTime,
            loopStart: webAudio._loopStart,   // already converted to seconds
            loopLength: webAudio._loopLength
        };
        seCacheOrder.push(url);
        while (seCacheOrder.length > seCacheSize) {
            delete seCache[seCacheOrder.shift()];
        }
    }

    var _WebAudio_load = WebAudio.prototype._load;
    WebAudio.prototype._load = function(url) {
        var cached = cacheGet(url);
        if (cached && WebAudio._context) {
            // Synchronous "load": the SE can start on the very same frame.
            this._buffer = cached.buffer;
            this._totalTime = cached.totalTime;
            this._loopStart = cached.loopStart;
            this._loopLength = cached.loopLength;
            this._onLoad();
        } else {
            _WebAudio_load.call(this, url);
        }
    };

    //=========================================================================
    // 5. decodeAudioData with an error callback + one retry
    //    (the stock engine fails 100% silently, which is how SEs "disappear"
    //    for the rest of the session under memory pressure)
    //=========================================================================

    WebAudio.prototype._onXhrLoad = function(xhr) {
        var array = xhr.response;
        if (Decrypter.hasEncryptedAudio) array = Decrypter.decryptArrayBuffer(array);
        this._readLoopComments(new Uint8Array(array));
        var self = this;
        WebAudio._context.decodeAudioData(array, function(buffer) {
            self._buffer = buffer;
            self._totalTime = buffer.duration;
            if (self._loopLength > 0 && self._sampleRate > 0) {
                self._loopStart /= self._sampleRate;
                self._loopLength /= self._sampleRate;
            } else {
                self._loopStart = 0;
                self._loopLength = self._totalTime;
            }
            cacheStore(self._url, self);
            self._onLoad();
        }, function() {
            if (!self._retriedDecode) {
                self._retriedDecode = true;
                setTimeout(function() {
                    self._load(self._url);
                }, 500);
            }
            // second failure: stay silent for this one sound instead of
            // crashing the game with a "Failed to load" error screen
        });
    };

    //=========================================================================
    // 6. Stop sounds with the native 'onended' event (drift-proof) instead
    //    of a wall-clock setTimeout that truncates SEs when audio lags
    //=========================================================================

    WebAudio.prototype._createEndTimer = function() {
        if (this._sourceNode && !this._sourceNode.loop) {
            var node = this._sourceNode;
            var self = this;
            if ('onended' in node) {
                node.onended = function() {
                    // ignore stale events from a node we already replaced
                    if (self._sourceNode === node) self.stop();
                };
            } else {
                // very old browser fallback: stock behavior + 200ms slack
                var endTime = this._startTime + this._totalTime / this._pitch;
                var delay = endTime - WebAudio._context.currentTime;
                this._endTimer = setTimeout(function() {
                    self.stop();
                }, delay * 1000 + 200);
            }
        }
    };

    //=========================================================================
    // 7. Explicit node disconnection (the v2 memory-leak fix)
    //=========================================================================

    WebAudio.prototype._removeNodes = function() {
        if (this._sourceNode) {
            try { this._sourceNode.onended = null; } catch (e) {}
            try { this._sourceNode.stop(0); } catch (e) {}
            try { this._sourceNode.disconnect(); } catch (e) {}
            this._sourceNode = null;
        }
        if (this._gainNode) {
            try { this._gainNode.disconnect(); } catch (e) {}
            this._gainNode = null;
        }
        if (this._pannerNode) {
            try { this._pannerNode.disconnect(); } catch (e) {}
            this._pannerNode = null;
        }
    };

    //=========================================================================
    // 8. Skip the panner node when there is no pan (one less node per SE)
    //=========================================================================

    var _WebAudio_createNodes = WebAudio.prototype._createNodes;
    WebAudio.prototype._createNodes = function() {
        _WebAudio_createNodes.call(this);
        if (this._pan === 0) {
            this._pannerNode = null;
        }
    };

    WebAudio.prototype._connectNodes = function() {
        var destination = WebAudio._masterGainNode || WebAudio._context.destination;
        this._sourceNode.connect(this._gainNode);
        if (this._pannerNode) {
            this._gainNode.connect(this._pannerNode);
            this._pannerNode.connect(destination);
        } else {
            this._gainNode.connect(destination);
        }
    };

    //=========================================================================
    // 9. SE concurrency cap + same-frame dedupe
    //=========================================================================

    var lastSePlayFrame = {};
    var _AudioManager_playSe = AudioManager.playSe;
    AudioManager.playSe = function(se) {
        if (se && se.name) {
            // parallel events love firing the same SE on the same frame;
            // playing it once is enough (and saves a whole audio chain)
            var frame = Graphics.frameCount;
            if (lastSePlayFrame[se.name] === frame) return;
            lastSePlayFrame[se.name] = frame;

            this._seBuffers = this._seBuffers.filter(function(audio) {
                return audio.isPlaying();
            });
            while (this._seBuffers.length >= maxSe) {
                this._seBuffers.shift().stop();
            }
        }
        _AudioManager_playSe.call(this, se);
    };

})();
