/*:
 * @plugindesc (v3.0) Title Screen Audio Unlock for OUYA / Crosswalk.
 * @author ryo/Gemini Pro
 *
 * @help
 * This plugin safely resolves the strict media playback policy of 
 * Chromium 44 (Crosswalk) on older Android consoles like the OUYA.
 * * It integrates directly into the game's Title Screen (Scene_Title).
 * * SCRIPT SEQUENCE:
 * 1) The title screen hides the menu and displays "Press any button...".
 * 2) Pressing a physical button wakes up the Chromium Gamepad API.
 * 3) The text changes to "Now, touch the touchpad...".
 * 4) Touching the touchpad triggers a legitimate native "User Gesture".
 * 5) WebAudio unlocks, the RPG Maker menu appears, and Gamepad focus is forced.
 *
 * IMPORTANT: Place this plugin AT THE TOP of your Plugin Manager list.
 */

(function() {

    var textStep1 = "Press any button on your controller";
    var textStep2 = "Now, touch the touchpad to start";

    var _unlocked = false;
    var _gamepadAwake = false;
    var _onTitleScreen = false;
    
    var _titleTextSprite = null;
    var _titleCommandWindow = null;

    // --- Force Focus to Game Canvas ---
    function forceFocus() {
        try { window.focus(); } catch(e) {}
        try {
            if (document.activeElement) document.activeElement.blur();
        } catch(e) {}
        var canvas = document.getElementById('GameCanvas') || document.querySelector('canvas');
        if (canvas) {
            try { canvas.focus(); } catch(e) {}
        }
    }

    // --- Unlock audio (Create phantom buffers to lift Chromium restrictions) ---
    function unlockAudio() {
        // 1. Resume native RPG Maker WebAudio if suspended
        try {
            if (typeof WebAudio !== 'undefined' && WebAudio._context && WebAudio._context.state === 'suspended') {
                WebAudio._context.resume();
            }
        } catch(e) {}

        // 2. Create a WebAudio phantom buffer (Standard iOS/Android workaround)
        try {
            var ctx = new (window.AudioContext || window.webkitAudioContext)();
            var buf = ctx.createBuffer(1, 1, 22050);
            var src = ctx.createBufferSource();
            src.buffer = buf;
            src.connect(ctx.destination);
            if (src.start) src.start(0); else src.noteOn(0);
        } catch(e) {}

        // 3. Create an HTML5 Audio phantom buffer
        try {
            var a = new Audio();
            a.src = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEARKwAAIhYAQACABAAZGF0YQAAAAA=';
            a.volume = 0;
            a.play();
        } catch(e) {}
    }

    // --- Finish unlock sequence and display Title Menu ---
    function finishUnlock() {
        if (_unlocked) return;
        _unlocked = true;

        unlockAudio();
        forceFocus();

        // If on Title Screen, hide instructions and show the command window
        if (_titleTextSprite) _titleTextSprite.visible = false;
        if (_titleCommandWindow) {
            _titleCommandWindow.visible = true;
            _titleCommandWindow.active = true;
        }

        // Hammer the focus to prevent the Touchpad "mouse click" from stealing it
        setTimeout(forceFocus, 100);
        setTimeout(forceFocus, 300);
    }

    // --- Triggered on a REAL hardware touch event ---
    function onTouch(e) {
        // Valid ONLY if the gamepad is awake and we are on the Title Screen
        if (_gamepadAwake && _onTitleScreen && !_unlocked) {
            if (e && e.preventDefault) e.preventDefault();
            finishUnlock();
        }
    }

    // Listen for hardware clicks (Bypasses Chromium security)
    document.addEventListener('touchstart', onTouch, true);
    document.addEventListener('mousedown', onTouch, true);

    // --- Input Hook (Gamepad check and lock) ---
    var _Input_update = Input.update;
    Input.update = function() {
        _Input_update.call(this);

        // Check if the Gamepad API has been awakened by the browser
        if (!_gamepadAwake) {
            var pads = [];
            // Anti-crash: getGamepads can return null on older browsers
            if (navigator.getGamepads) {
                pads = navigator.getGamepads() || [];
            } else if (navigator.webkitGetGamepads) {
                pads = navigator.webkitGetGamepads() || [];
            }
            
            for (var i = 0; i < pads.length; i++) {
                var gp = pads[i];
                if (!gp) continue;
                for (var b = 0; b < gp.buttons.length; b++) {
                    var btn = gp.buttons[b];
                    var pressed = (typeof btn === 'object') ? btn.pressed : (btn > 0.5);
                    if (pressed) {
                        _gamepadAwake = true;
                        break;
                    }
                }
                if (_gamepadAwake) break;
            }
        }

        // Keep inputs cleared (muted) until the touchpad sequence is complete
        if (!_unlocked) {
            this.clear();
        }
    };

    // --- Scene_Title Hook (Visual modification) ---
    var _Scene_Title_create = Scene_Title.prototype.create;
    Scene_Title.prototype.create = function() {
        _Scene_Title_create.call(this);
        
        _onTitleScreen = true;
        _titleCommandWindow = this._commandWindow;

        // Modify the screen if audio is still locked
        if (!_unlocked) {
            // Hide menu commands (New Game, Continue)
            this._commandWindow.visible = false;
            this._commandWindow.active = false;

            // Create instruction text
            _titleTextSprite = new Sprite(new Bitmap(Graphics.width, Graphics.height));
            _titleTextSprite.bitmap.fontSize = 36;
            _titleTextSprite.bitmap.textColor = '#ffffff';
            _titleTextSprite.bitmap.outlineColor = 'black';
            _titleTextSprite.bitmap.outlineWidth = 4;
            this.addChild(_titleTextSprite);

            this._lastTextState = -1; // State manager to avoid redrawing every frame
        }
    };

    var _Scene_Title_update = Scene_Title.prototype.update;
    Scene_Title.prototype.update = function() {
        _Scene_Title_update.call(this);

        if (!_unlocked && _titleTextSprite) {
            // Smooth blinking effect
            _titleTextSprite.opacity = (Math.sin(Graphics.frameCount * 0.05) * 127) + 128;

            // Update text based on the current step (0 or 1)
            var currentTextState = _gamepadAwake ? 1 : 0;
            if (this._lastTextState !== currentTextState) {
                this._lastTextState = currentTextState;
                _titleTextSprite.bitmap.clear();
                
                var textToShow = _gamepadAwake ? textStep2 : textStep1;
                _titleTextSprite.bitmap.drawText(textToShow, 0, Graphics.height - 150, Graphics.width, 48, 'center');
            }
        }
    };

    var _Scene_Title_terminate = Scene_Title.prototype.terminate;
    Scene_Title.prototype.terminate = function() {
        _Scene_Title_terminate.call(this);
        _onTitleScreen = false; // Security when leaving the title screen
    };

})();