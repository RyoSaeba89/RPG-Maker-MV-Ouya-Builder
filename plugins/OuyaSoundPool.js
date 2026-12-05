//=============================================================================
// OuyaSoundPool.js
//=============================================================================
/*:
 * @plugindesc (v1.0) OUYA: play sound effects with Android's native audio (SoundPool) instead of WebAudio.
 * @author ryo / Ouya Saviors
 *
 * @help
 * Needs the RPG Maker MV OUYA Builder wrapper (it provides window.OuyaAudio);
 * in a browser or another wrapper this plugin does nothing.
 *
 * Sound effects (audio/se) are decoded once by Android when the game starts
 * and played natively: no WebAudio decoding in the game's process, no
 * per-play download, low latency. Volume, pan and pitch are kept. Anything
 * the native side does not have (encrypted .rpgmvo audio, a file that failed
 * to load) falls back to the normal WebAudio path.
 *
 * Place it BELOW OuyaAudioFix in the Plugin Manager.
 * BGM, BGS and ME are not affected.
 */
(function () {
    var A = window.OuyaAudio;
    if (!A) return;

    A.preload('audio/se');

    var playing = [];   // native stream ids, for stopSe()

    function playNative(se) {
        if (!se || !se.name) return false;
        var master = typeof WebAudio._masterVolume === 'number' ? WebAudio._masterVolume : 1;
        var volume = master * AudioManager._seVolume * (se.volume || 0) / 10000;
        var id = A.play('audio/se/' + se.name, volume, (se.pan || 0) / 100, (se.pitch || 100) / 100);
        if (!id) return false;
        playing.push(id);
        if (playing.length > 32) playing.shift();
        return true;
    }

    var _playSe = AudioManager.playSe;
    AudioManager.playSe = function (se) {
        if (!playNative(se)) _playSe.call(this, se);
    };

    var _playStaticSe = AudioManager.playStaticSe;
    AudioManager.playStaticSe = function (se) {
        if (!playNative(se)) _playStaticSe.call(this, se);
    };

    var _stopSe = AudioManager.stopSe;
    AudioManager.stopSe = function () {
        playing.forEach(function (id) { A.stop(id); });
        playing = [];
        _stopSe.call(this);
    };
})();
