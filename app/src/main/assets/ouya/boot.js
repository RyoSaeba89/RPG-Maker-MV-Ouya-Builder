// Loaded just before the game's main.js (added to the packaged index.html by app/build.gradle): puts the OUYA
// scripts after the game's own plugins, so nothing has to be installed in RPG Maker.
(function() {
    var OURS = ['OuyaCore', 'OuyaAudio', 'OuyaWebGL'];
    var setup = PluginManager.setup;
    PluginManager.setup = function(plugins) {
        setup.call(this, plugins);
        OURS.forEach(function(name) { this.loadScript('../../../ouya/' + name + '.js'); }, this);
    };
})();
