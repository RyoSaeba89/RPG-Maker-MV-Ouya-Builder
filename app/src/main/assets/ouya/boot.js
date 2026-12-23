// Loaded just before the game's main.js (added to the packaged index.html by app/build.gradle): puts the OUYA
// scripts after the game's own plugins, so nothing has to be installed in RPG Maker.
(function() {
    var OURS = ['OuyaCore', 'OuyaAudio', 'OuyaWebGL'];
    var IGNORED = [
        'AudioUnlockScreen', 'OuyaAudioFix', 'OuyaSoundPool', 'OuyaWebGL',   // older versions of this builder's plugins
        'TDDP_PreloadManager'   // loads everything in advance (1 GB of RAM) and stops the game if its index file is missing
    ];
    var setup = PluginManager.setup;
    PluginManager.setup = function(plugins) {
        setup.call(this, plugins.filter(function(p) { return IGNORED.indexOf(p.name) < 0; }));
        OURS.forEach(function(name) { this.loadScript('../../../ouya/' + name + '.js'); }, this);
    };
})();
