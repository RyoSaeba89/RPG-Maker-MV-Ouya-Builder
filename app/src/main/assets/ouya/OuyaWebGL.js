//=============================================================================
// OuyaWebGL.js
//=============================================================================
// Makes MV's WebGL renderer fast on weak GPUs (OUYA / Tegra 3), with the same image. Loaded by the app.
// - The screen tone filter only runs when the screen has a tone.
// - The window pass only runs when open windows overlap.
// - Sprites use a one-texture shader (no per-pixel texture tests).
// - Map tiles are drawn straight from the tileset images with a one-line
//   shader, instead of through four 2048x2048 copies (64 MB) and a long one.
// - A background that does not repeat on screen is drawn as a plain picture.
// - The enemy bars of the PrettySleekGauges plugin are only drawn again when they change.
(function() {
    'use strict';

    PIXI.settings.SPRITE_MAX_TEXTURES = 1;

    //-------------------------------------------------------------------------
    // Tone filter: skipped while the tone is neutral
    //-------------------------------------------------------------------------
    var createTone = Spriteset_Base.prototype.createWebGLToneChanger;
    Spriteset_Base.prototype.createWebGLToneChanger = function() {
        createTone.call(this);
        this._toneFilter.enabled = false;       // a new spriteset starts with a neutral tone
    };
    var updateTone = Spriteset_Base.prototype.updateWebGLToneChanger;
    Spriteset_Base.prototype.updateWebGLToneChanger = function() {
        updateTone.call(this);
        this._toneFilter.enabled = this._tone.some(function(v) { return v !== 0; });
    };

    //-------------------------------------------------------------------------
    // Windows: the off-screen pass is only needed to cut a window out of another
    //-------------------------------------------------------------------------
    function openWindowsOverlap(windows) {
        for (var i = 0; i < windows.length; i++) {
            for (var j = i + 1; j < windows.length; j++) {
                var a = windows[i], b = windows[j];
                if (a.x < b.x + b.width && b.x < a.x + a.width &&
                    a.y < b.y + b.height && b.y < a.y + a.height) return true;
            }
        }
        return false;
    }
    var renderWindows = WindowLayer.prototype.renderWebGL;
    WindowLayer.prototype.renderWebGL = function(renderer) {
        if (!this.visible || !this.renderable) return;
        var open = this.children.filter(function(c) { return c._isWindow && c.visible && c.openness > 0; });
        if (openWindowsOverlap(open)) return renderWindows.call(this, renderer);
        open.forEach(function(c) { c.renderWebGL(renderer); });
        this.children.forEach(function(c) { if (!c._isWindow) c.renderWebGL(renderer); });
    };

    //-------------------------------------------------------------------------
    // Battle backgrounds, parallaxes: the repeating shader is only needed when the picture repeats
    //-------------------------------------------------------------------------
    var renderTiling = TilingSprite.prototype._renderWebGL;
    TilingSprite.prototype._renderWebGL = function(renderer) {
        if (this._bitmap && this._bitmap === ImageManager.loadEmptyBitmap()) return;     // MV's "no picture"
        var t = this._texture, f = t.frame, x = -this.tilePosition.x, y = -this.tilePosition.y;
        if (!t.valid || t.rotate || t.trim || x < 0 || y < 0 || x + this._width > f.width || y + this._height > f.height ||
            this.tileScale.x !== 1 || this.tileScale.y !== 1 || this.tileTransform.rotation) {
            return renderTiling.call(this, renderer);
        }
        if (this._bitmap) {
            this._bitmap.touch();
            this._bitmap.checkDirty();
        }
        var plain = this._ouyaPlain || (this._ouyaPlain = new PIXI.Sprite());
        if (plain.texture.baseTexture !== t.baseTexture) plain.texture = new PIXI.Texture(t.baseTexture);
        var frame = plain.texture.frame;
        if (frame.x !== f.x + x || frame.y !== f.y + y || frame.width !== this._width || frame.height !== this._height) {
            plain.texture.frame = new PIXI.Rectangle(f.x + x, f.y + y, this._width, this._height);
        }
        plain.anchor.copy(this.anchor);
        this.worldTransform.copy(plain.transform.worldTransform);
        plain.transform._worldID++;
        plain.worldAlpha = this.worldAlpha;
        plain.tint = this.tint;
        plain.blendMode = this.blendMode;
        plain._renderWebGL(renderer);
    };

    //-------------------------------------------------------------------------
    // Tilemap
    //-------------------------------------------------------------------------
    var tilemap = PIXI.tilemap;
    var FLOATS = 6;                             // x, y, u, v, animX, animY
    var CELL = 12;                              // finest grid of MV's tile pieces (quarter of 48)
    var VERT = 'attribute vec2 aVertexPosition;attribute vec2 aTextureCoord;attribute vec2 aAnim;' +
        'uniform mat3 projectionMatrix;uniform vec2 animationFrame;uniform vec2 uTexel;varying highp vec2 vTextureCoord;' +
        'void main(void){gl_Position=vec4((projectionMatrix*vec3(aVertexPosition,1.0)).xy,0.0,1.0);' +
        'vTextureCoord=(aTextureCoord+aAnim*animationFrame)*uTexel;}';
    var FRAG = '#ifdef GL_FRAGMENT_PRECISION_HIGH\nvarying highp vec2 vTextureCoord;\n#else\nvarying mediump vec2 vTextureCoord;\n#endif\nuniform sampler2D uSampler;' +
        'void main(void){gl_FragColor=texture2D(uSampler,vTextureCoord);}';
    var SHADOW_VERT = 'attribute vec2 aVertexPosition;uniform mat3 projectionMatrix;' +
        'void main(void){gl_Position=vec4((projectionMatrix*vec3(aVertexPosition,1.0)).xy,0.0,1.0);}';
    var SHADOW_FRAG = 'uniform vec4 shadowColor;void main(void){gl_FragColor=shadowColor;}';

    var contextChange = tilemap.TileRenderer.prototype.onContextChange;
    tilemap.TileRenderer.prototype.onContextChange = function() {
        contextChange.call(this);
        this.ouyaTiles = new PIXI.Shader(this.renderer.gl, VERT, FRAG);
        this.ouyaShadow = new PIXI.Shader(this.renderer.gl, SHADOW_VERT, SHADOW_FRAG);
    };
    // The 2048x2048 atlases are only needed by the point-sprite shader (squareShader option).
    var initBounds = tilemap.TileRenderer.prototype.initBounds;
    tilemap.TileRenderer.prototype.initBounds = function() {};
    var bindTextures = tilemap.TileRenderer.prototype.bindTextures;
    tilemap.TileRenderer.prototype.bindTextures = function(renderer, shader, textures) {
        if (!this.boundSprites.length) initBounds.call(this);
        bindTextures.call(this, renderer, shader, textures);
    };

    // Sorts the rectangles into as few single-texture passes as possible. A rectangle never
    // goes into an earlier pass than one it covers, so the result is the same as in-order drawing.
    function buildPasses(points, textures) {
        var passes = [], last = {};
        for (var i = 0; i < points.length; i += 9) {
            var id = points[i + 8], x = points[i + 2], y = points[i + 3], w = points[i + 4], h = points[i + 5];
            if (id >= 0) {
                var base = textures[id] && textures[id].baseTexture;
                if (!base || points[i] >= base.width || points[i + 1] >= base.height) continue;   // outside the image
            }
            var x0 = Math.floor(x / CELL), x1 = Math.ceil((x + w) / CELL);
            var y0 = Math.floor(y / CELL), y1 = Math.ceil((y + h) / CELL);
            var p = 0, cx, cy;
            for (cy = y0; cy < y1; cy++) for (cx = x0; cx < x1; cx++) p = Math.max(p, last[cy * 4096 + cx] || 0);
            while (p < passes.length && passes[p].id !== id) p++;
            if (p === passes.length) passes.push({ id: id, rects: [] });
            passes[p].rects.push(i);
            for (cy = y0; cy < y1; cy++) for (cx = x0; cx < x1; cx++) last[cy * 4096 + cx] = p;
        }
        return passes;
    }

    function fillVertices(points, passes, arr) {
        var n = 0;
        passes.forEach(function(pass) {
            pass.start = n / (4 * FLOATS);
            pass.rects.forEach(function(i) {
                var u = points[i], v = points[i + 1], x = points[i + 2], y = points[i + 3];
                var w = points[i + 4], h = points[i + 5], ax = points[i + 6], ay = points[i + 7];
                for (var k = 0; k < 4; k++) {   // same corner order as the plugin's index buffer
                    var r = k === 1 || k === 2 ? w : 0, b = k >= 2 ? h : 0;
                    arr[n++] = x + r; arr[n++] = y + b; arr[n++] = u + r; arr[n++] = v + b; arr[n++] = ax; arr[n++] = ay;
                }
            });
            pass.count = pass.rects.length;
        });
        return n;
    }

    function createVao(renderer, vb) {
        var gl = renderer.gl, tile = renderer.plugins.tilemap, stride = FLOATS * 4, a = tile.ouyaTiles.attributes;
        vb.vao.destroy();
        vb.vao = renderer.createVao().addIndex(tile.indexBuffer)
            .addAttribute(vb.vb, a.aVertexPosition, gl.FLOAT, false, stride, 0)
            .addAttribute(vb.vb, a.aTextureCoord, gl.FLOAT, false, stride, 8)
            .addAttribute(vb.vb, a.aAnim, gl.FLOAT, false, stride, 16);
        vb.shadowVao = renderer.createVao().addIndex(tile.indexBuffer)
            .addAttribute(vb.vb, tile.ouyaShadow.attributes.aVertexPosition, gl.FLOAT, false, stride, 0);
    }
    var removeVb = tilemap.TileRenderer.prototype.removeVb;
    tilemap.TileRenderer.prototype.removeVb = function(id) {
        if (this.vbs[id] && this.vbs[id].shadowVao) this.vbs[id].shadowVao.destroy();
        removeVb.call(this, id);
    };

    function renderLayer(layer, renderer, matrix, shadowColor) {
        var points = layer.pointsBuf, textures = layer.textures, tile = renderer.plugins.tilemap, gl = renderer.gl;
        if (!points.length || !textures.length) return;
        for (var i = 0; i < textures.length; i++) if (!textures[i] || !textures[i].valid) return;
        var vb = tile.getVb(layer.vbId);
        if (!vb) {
            vb = tile.createVb(false);
            createVao(renderer, vb);
            layer.vbId = vb.id;
            layer.modificationMarker = 0;
        }
        if (layer.modificationMarker !== points.length) {
            layer.modificationMarker = points.length;
            layer.ouyaPasses = buildPasses(points, textures);
            var size = points.length / 9 * 4 * FLOATS;
            if (!layer.vbArray || layer.vbArray.length < size) layer.vbArray = new Float32Array(size * 2);
            fillVertices(points, layer.ouyaPasses, layer.vbArray);
            tile.checkIndexBuffer(points.length / 9);
            renderer.bindVao(null);
            vb.vb.upload(layer.vbArray, 0, false);
        }
        layer.ouyaPasses.forEach(function(pass) {
            var shader = pass.id < 0 ? tile.ouyaShadow : tile.ouyaTiles;
            renderer.bindShader(shader);
            shader.uniforms.projectionMatrix = matrix;
            if (pass.id < 0) {
                shader.uniforms.shadowColor = shadowColor;
            } else {
                var base = textures[pass.id].baseTexture;
                shader.uniforms.animationFrame = tile.tileAnim;
                shader.uniforms.uTexel = [1 / base.width, 1 / base.height];
                shader.uniforms.uSampler = renderer.bindTexture(base);
            }
            renderer.bindVao(pass.id < 0 ? vb.shadowVao : vb.vao);
            gl.drawElements(gl.TRIANGLES, pass.count * 6, gl.UNSIGNED_SHORT, pass.start * 12);
        });
    }

    var renderComposite = tilemap.CompositeRectTileLayer.prototype.renderWebGL;
    tilemap.CompositeRectTileLayer.prototype.renderWebGL = function(renderer) {
        if (this.useSquare) return renderComposite.call(this, renderer);
        renderer.setObjectRenderer(renderer.plugins.tilemap);
        this._globalMat = this._globalMat || new PIXI.Matrix();
        renderer._activeRenderTarget.projectionMatrix.copy(this._globalMat).append(this.worldTransform);
        var matrix = this._globalMat.toArray(true);
        for (var i = 0; i < this.children.length; i++) renderLayer(this.children[i], renderer, matrix, this.shadowColor);
    };

    //-------------------------------------------------------------------------
    // PrettySleekGauges plugin: the enemy bars, a picture as big as the screen, were drawn again at each game step
    // even when nothing changed (battle on the GameStick: 3 fps). Now once per drawn frame, and only while they change.
    //-------------------------------------------------------------------------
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

    // For tests outside the game
    if (typeof module !== 'undefined') module.exports = { buildPasses: buildPasses };
})();
