//=============================================================================
// PrettySleekGaugesFix.js
//=============================================================================
/*:
 * @plugindesc Optional. Faster battles with the PrettySleekGauges plugin, same picture.
 * @author RPG-Maker-MV-Ouya-Builder
 *
 * @help
 * Only for games that use PrettySleekGauges with enemy bars.
 * Copy this file into js/plugins and place it BELOW PrettySleekGauges in the
 * Plugin Manager. PrettySleekGauges itself is not included and not changed.
 *
 * The enemy bars, a picture as big as the screen, are drawn again at each game
 * step even when nothing changes. With this plugin: once per drawn frame, and
 * only while they change.
 */
(function() {
    'use strict';

    var Bars = window.Window_EnemyHPBars;
    if (Bars && Bars.prototype.hasOwnProperty('update') && window.Special_Gauge && Special_Gauge.prototype.doneUpdating) {
        var drawBars = Bars.prototype.update;
        Bars.prototype.update = function() {
            var sprites = this._enemySprites, gauges = this._gauges || {};
            var state = $gameTroop.members().map(function(e, i) {
                var s = sprites[i];
                return [e.enemyId(), e.screenX(), e.screenY(), e.isHidden(), e.hp, e.mhp, e.mp, e.mmp, e.tp, s && s.width, s && s.height].join();
            }).join(';');
            if (state !== this._ouyaState) {
                this._ouyaState = state;
                return drawBars.call(this);
            }
            if (Object.keys(gauges).some(function(k) { return !gauges[k].doneUpdating(); })) this._ouyaDraw = true;
            Window_Base.prototype.update.call(this);        // moves the gauges
        };
        var transform = Bars.prototype.updateTransform;
        Bars.prototype.updateTransform = function() {       // called once per drawn frame
            if (this._ouyaDraw) {
                this._ouyaDraw = false;
                var update = Window_Base.prototype.update;
                Window_Base.prototype.update = function() {};       // the gauges have already moved
                try { drawBars.call(this); } finally { Window_Base.prototype.update = update; }
            }
            transform.call(this);
        };
    }
})();
