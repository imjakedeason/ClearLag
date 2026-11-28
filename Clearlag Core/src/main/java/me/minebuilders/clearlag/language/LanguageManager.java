package me.minebuilders.clearlag.language;

import me.minebuilders.clearlag.Clearlag;
import me.minebuilders.clearlag.Util;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.config.ConfigHandler;
import me.minebuilders.clearlag.language.messages.Message;
import me.minebuilders.clearlag.modules.BroadcastHandler;
import me.minebuilders.clearlag.modules.ClearlagModule;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/**
 * Loads ClearLag's independently maintained English language file.
 *
 * The bundled English.lang is copied to plugins/ClearLag/languages/ on first
 * startup. The on-disk file is the server owner's editable copy; missing keys
 * fall back to the bundled defaults.
 */
public class LanguageManager extends ClearlagModule {

    @AutoWire
    private BroadcastHandler broadcastHandler;

    @AutoWire
    private ConfigHandler config;

    private LanguageLoader languageLoader;

    public Message getMessage(String key) {
        return languageLoader.getMessageByKey(key);
    }

    public LanguageLoader getLanguageLoader() {
        return languageLoader;
    }

    @Override
    public void setEnabled() {
        super.setEnabled();
        reloadLanguage();
    }

    /**
     * Reloads the local English file and re-injects messages into wired modules.
     * This also allows /lagg reload to pick up edits without a server restart.
     */
    public void reloadLanguage() {
        languageLoader = new LanguageLoader(broadcastHandler);

        final File languageDirectory = new File(Clearlag.getInstance().getDataFolder(), "languages");
        final File englishFile = new File(languageDirectory, "English.lang");

        try {
            if (!languageDirectory.exists() && !languageDirectory.mkdirs()) {
                throw new IllegalStateException("Could not create " + languageDirectory.getAbsolutePath());
            }

            if (!englishFile.exists()) {
                Clearlag.getInstance().saveResource("languages/English.lang", false);
            }

            try (InputStream defaults = Clearlag.class.getResourceAsStream("/languages/English.lang")) {
                if (defaults == null) {
                    throw new IllegalStateException("Bundled languages/English.lang is missing from the plugin JAR");
                }
                languageLoader.setFallbackLanguageMap(defaults);
            }

            try (InputStream custom = new FileInputStream(englishFile)) {
                languageLoader.setLanguageMap(custom);
            }

            Util.log("Loaded ClearLag language: English (" + englishFile.getPath() + ")");

        } catch (Exception e) {
            Util.warning("Could not load the editable English.lang file. Falling back to the bundled English defaults.");
            e.printStackTrace();

            try (InputStream defaults = Clearlag.class.getResourceAsStream("/languages/English.lang")) {
                if (defaults == null) {
                    throw new IllegalStateException("Bundled languages/English.lang is missing from the plugin JAR");
                }
                languageLoader.setLanguageMap(defaults);
            } catch (Exception fallbackError) {
                Util.warning("Failed to load bundled English language defaults.");
                fallbackError.printStackTrace();
                return;
            }
        }

        for (Object object : Clearlag.getInstance().getAutoWirer().getWires()) {
            try {
                languageLoader.wireInMessages(object);
            } catch (Exception e) {
                Util.warning("Failed to inject a ClearLag language message into " + object.getClass().getName());
                e.printStackTrace();
            }
        }
    }
}
