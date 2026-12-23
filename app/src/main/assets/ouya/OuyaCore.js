//=============================================================================
// OuyaCore.js - loaded by the app, nothing to install in RPG Maker
//=============================================================================
(function() {
    'use strict';

    // MV asks for the slow canvas renderer on every mobile device. WebGL works here.
    SceneManager.shouldUseCanvasRenderer = function() { return false; };

    // A missing picture cannot come back in an APK: go on with an empty one instead of a "Loading Error" screen.
    var requestImage = Bitmap.prototype._requestImage;
    Bitmap.prototype._requestImage = function(url) {
        if (/^data:/.test(url) || (typeof Decrypter !== 'undefined' && Decrypter.hasEncryptedImages && !Decrypter.checkImgIgnore(url))) {
            return requestImage.call(this, url);
        }
        this._loader = this._loader || missing.bind(this, url);
        requestImage.call(this, url);
    };
    var EMPTY = 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';
    function missing(url) {
        console.warn('Missing picture: ' + url);
        this._image.src = EMPTY;
    }

    // Draw at the game's own size: the surface is enlarged by the display hardware instead of the GPU.
    var D = window.OuyaDisplay, surface = '';
    function fitSurface() {
        if (!D || !Graphics._stretchEnabled || !Graphics._width || !Graphics._height) return;
        var w = D.width(), h = D.height();
        var scale = Math.min(w / Graphics._width, h / Graphics._height);
        if (!(scale > 1)) return;
        var fit = function(view, game) {        // same parity as the game: whole pixels on both sides of the picture
            var n = Math.round(view / scale);
            return (n - game) % 2 ? n + 1 : n;
        };
        var sw = fit(w, Graphics._width), sh = fit(h, Graphics._height);
        if (surface === sw + 'x' + sh) return;
        surface = sw + 'x' + sh;
        var ratio = w / window.innerWidth, html = document.documentElement.style;
        html.width = sw * scale / ratio + 'px';
        html.height = sh * scale / ratio + 'px';
        html.overflow = 'hidden';
        html.transformOrigin = '0 0';
        html.transform = 'scale(' + 1 / scale + ')';
        D.setSurface(sw, sh);
    }
    ['_createAllElements', '_updateAllElements'].forEach(function(name) {
        var original = Graphics[name];
        Graphics[name] = function() {
            original.call(this);
            fitSurface();
        };
    });
})();
