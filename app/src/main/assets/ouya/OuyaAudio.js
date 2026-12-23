//=============================================================================
// OuyaAudio.js - loaded by the app, nothing to install in RPG Maker
//=============================================================================
// Every sound goes to Android's own audio (window.OuyaAudio, AudioEngine.java) instead of the browser:
// no half-second delay on effects, no 80 s of music decoded at once, nothing left mute after a pause.
(function() {
    'use strict';
    var A = window.OuyaAudio;
    if (!A) return;

    var live = {};      // play id -> NativeSound
    var lastId = 0;
    var lengths = {};   // effect -> milliseconds

    // Called by AudioEngine.java
    window.OuyaAudioEvents = {
        lengths: function(table) { lengths = table; },
        ended: function(id) { if (live[id]) live[id].stop(); }
    };

    // Same interface as MV's WebAudio objects.
    function NativeSound(name) {
        this._name = name;
        this._volume = 1;
        this._pan = 0;
        this._pitch = 1;
        this._id = 0;
        this._until = 0;
        this._stopListeners = [];
    }
    function gain(sound) {
        return sound._volume * (typeof WebAudio._masterVolume === 'number' ? WebAudio._masterVolume : 1);
    }
    ['volume', 'pan', 'pitch'].forEach(function(key) {
        Object.defineProperty(NativeSound.prototype, key, {
            get: function() { return this['_' + key]; },
            set: function(value) {
                if (this['_' + key] === value) return;
                this['_' + key] = value;
                this._update();
            },
            configurable: true
        });
    });
    Object.defineProperty(NativeSound.prototype, 'url', { get: function() { return this._name; }, configurable: true });

    NativeSound.prototype._update = function() {
        if (this.isPlaying()) A.update(this._id, gain(this), this._pan, this._pitch);
    };
    NativeSound.prototype.play = function(loop, offset) {
        this._halt();
        this._id = ++lastId;
        live[this._id] = this;
        // Android 4.1 does not tell when a preloaded effect ends; the other sounds send "ended".
        this._until = !loop && lengths[this._name] ? Date.now() + lengths[this._name] / Math.max(0.5, Math.min(2, this._pitch)) + 200 : Infinity;
        A.play(this._id, this._name, !!loop, offset || 0, gain(this), this._pan, this._pitch);
    };
    NativeSound.prototype._halt = function() {
        if (this.isPlaying()) A.stop(this._id);
        delete live[this._id];
        this._id = 0;
    };
    NativeSound.prototype.stop = function() {
        this._halt();
        while (this._stopListeners.length > 0) this._stopListeners.shift()();
    };
    NativeSound.prototype.isPlaying = function() {
        if (this._id && Date.now() >= this._until) {
            delete live[this._id];
            this._id = 0;
        }
        return this._id > 0;
    };
    NativeSound.prototype.seek = function() { return this.isPlaying() ? A.position(this._id) : 0; };
    NativeSound.prototype.fadeIn = function(seconds) { if (this.isPlaying()) A.fade(this._id, true, seconds); };
    NativeSound.prototype.fadeOut = function(seconds) { if (this.isPlaying()) A.fade(this._id, false, seconds); };
    NativeSound.prototype.isReady = function() { return true; };
    NativeSound.prototype.isError = function() { return false; };
    NativeSound.prototype.clear = function() { this.stop(); };
    NativeSound.prototype.addLoadListener = function(listener) { listener(); };
    NativeSound.prototype.addStopListener = function(listener) { this._stopListeners.push(listener); };

    AudioManager.shouldUseHtml5Audio = function() { return false; };
    AudioManager.createBuffer = function(folder, name) {
        return new NativeSound(this._path + folder + '/' + name);
    };

    var setMasterVolume = WebAudio.setMasterVolume;
    if (setMasterVolume) {
        WebAudio.setMasterVolume = function(value) {
            setMasterVolume.call(this, value);
            Object.keys(live).forEach(function(id) { live[id]._update(); });
        };
    }
    // For plugins that still use WebAudio themselves: MV can stay mute for good after a pause.
    WebAudio._shouldMuteOnHide = function() { return false; };
    // MV opens a WebAudio output at start-up, which mixes silence for ever: asleep until something plays through it.
    var createContext = WebAudio._createContext;
    WebAudio._createContext = function() {
        createContext.call(this);
        if (this._context && this._context.suspend) this._context.suspend();
    };
    var startPlaying = WebAudio.prototype._startPlaying;
    WebAudio.prototype._startPlaying = function() {
        if (WebAudio._context.state === 'suspended') WebAudio._context.resume();
        startPlaying.apply(this, arguments);
    };

    // For tests outside the game
    if (typeof module !== 'undefined') module.exports = { NativeSound: NativeSound };
})();
