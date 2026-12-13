package dev.freebuff.launcher.ui;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextInputControl;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * Launcher i18n. Bundles live at {@code /i18n/centuria_<code>.properties}
 * (UTF-8) and cover every UI string. Texts created through {@link #bind}
 * update live when the language changes in Settings; imperative status
 * strings resolve through {@link #tr} at call time.
 */
public final class Lang {

    /** A supported UI language. */
    public enum Language {
        TURKISH("tr", "Türkçe"),
        ENGLISH("en", "English"),
        SPANISH("es", "Español"),
        PORTUGUESE("pt", "Português"),
        GERMAN("de", "Deutsch"),
        CHINESE("zh", "中文"),
        JAPANESE("ja", "日本語"),
        RUSSIAN("ru", "Русский"),
        FRENCH("fr", "Français");

        /** Bundle code ({@code /i18n/centuria_<code>.properties}). */
        public final String code;
        /** Native display name for the selector. */
        public final String displayName;

        Language(String code, String displayName) {
            this.code = code;
            this.displayName = displayName;
        }

        /** @return the language with this code, or ENGLISH. */
        public static Language byCode(String code) {
            for (Language language : values()) {
                if (language.code.equals(code)) {
                    return language;
                }
            }
            return ENGLISH;
        }
    }

    /** All supported languages, in selector order. */
    public static final List<Language> LANGUAGES = Arrays.asList(Language.values());

    private static final java.util.Map<String,ResourceBundle> BUNDLES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ObjectProperty<Language> CURRENT =
            new SimpleObjectProperty<>(Language.ENGLISH);
    private static final ObjectProperty<ResourceBundle> BUNDLE =
            new SimpleObjectProperty<>(load("en"));

    static {
        // Keep the bundle in lockstep with the language property.
        CURRENT.addListener((obs, old, language) -> BUNDLE.set(load(language.code)));
    }

    public static StringBinding authErrorBinding(dev.freebuff.launcher.auth.AuthException error) {
        return Bindings.createStringBinding(()->authError(error),BUNDLE,CURRENT);
    }

    public static String authError(dev.freebuff.launcher.auth.AuthException error) {
        String message=tr(error.messageKey());
        return error.httpStatus()==403
            ? tr("auth.error.diagnostic403", tr("auth.service."+error.stage().name()), message)
            : message;
    }

    private Lang() {
    }

    public static javafx.scene.control.Button button(String key,Object... args) {
        var button=new javafx.scene.control.Button();bind(button,key,args);return button;
    }
    public static javafx.scene.control.Label label(String key,Object... args) {
        var label=new javafx.scene.control.Label();bind(label,key,args);return label;
    }

    /** @return the current language property (Settings binds/observes this). */
    public static ObjectProperty<Language> languageProperty() {
        return CURRENT;
    }
    public static javafx.beans.Observable strings(){return BUNDLE;}

    /** @return the current language. */
    public static Language language() {
        return CURRENT.get();
    }

    /** Switches the UI language (all bound texts update immediately). */
    public static void setLanguage(Language language) {
        CURRENT.set(language);
    }

    /** Switches by code, falling back to English for unknown codes. */
    public static void setLanguageCode(String code) {
        setLanguage(Language.byCode(code));
    }

    /** @return the localized string, or the key itself when missing. */
    public static String tr(String key, Object... args) {
        ResourceBundle bundle=BUNDLE.get();
        if(!bundle.containsKey(key))bundle=load("en");
        if(!bundle.containsKey(key))return key;
        String pattern=bundle.getString(key);
        return args.length==0?pattern:MessageFormat.format(pattern,args);
    }

    /**
     * Binds a label/button/menu text to a key so it re-localizes live.
     */
    public static void bind(Labeled control, String key, Object... args) {
        control.textProperty().bind(binding(key, args));
    }

    /** @return a live string binding for the key (for custom bindings). */
    public static StringBinding bindingText(String key, Object... args) {
        return binding(key, args);
    }

    /** Binds a text-input prompt text to a key (live). */
    public static void bindPrompt(TextInputControl input, String key) {
        input.promptTextProperty().bind(binding(key));
    }

    private static StringBinding binding(String key, Object... args) {
        return Bindings.createStringBinding(
                () -> tr(key, args),
                BUNDLE, CURRENT);
    }

    private static ResourceBundle load(String code) {
        return BUNDLES.computeIfAbsent(Language.byCode(code).code,Lang::readBundle);
    }

    private static ResourceBundle readBundle(String code) {
        String resource = "/i18n/centuria_" + code + ".properties";
        try (InputStream in = Lang.class.getResourceAsStream(resource)) {
            if (in == null) {
                return loadFallback();
            }
            java.util.Properties values=new java.util.Properties();
            values.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            InputStream ux=Lang.class.getResourceAsStream("/i18n/ux_"+code+".properties");
            if(ux==null)ux=Lang.class.getResourceAsStream("/i18n/ux_en.properties");
            if(ux!=null)try(InputStream extra=ux){values.load(new InputStreamReader(extra,StandardCharsets.UTF_8));}
            try(InputStream auth=Lang.class.getResourceAsStream("/i18n/auth_en.properties")){if(auth!=null)values.load(new InputStreamReader(auth,StandardCharsets.UTF_8));}
            if(!code.equals("en"))try(InputStream auth=Lang.class.getResourceAsStream("/i18n/auth_"+code+".properties")){if(auth!=null)values.load(new InputStreamReader(auth,StandardCharsets.UTF_8));}
            return new ResourceBundle(){
                protected Object handleGetObject(String key){return values.getProperty(key);}
                public java.util.Enumeration<String> getKeys(){return java.util.Collections.enumeration(values.stringPropertyNames());}
            };
        } catch (Exception e) {
            return loadFallback();
        }
    }

    private static ResourceBundle loadFallback() {
        // Empty bundle: keys render as-is instead of throwing.
        return new ListResourceBundleEmpty().bundle();
    }

    private static final class ListResourceBundleEmpty {
        ResourceBundle bundle() {
            return new ResourceBundle() {
                @Override
                protected Object handleGetObject(String key) {
                    return null;
                }

                @Override
                public java.util.Enumeration<String> getKeys() {
                    return java.util.Collections.emptyEnumeration();
                }
            };
        }
    }

    /** Convenience for locale-sensitive data (dates etc.): current locale. */
    public static Locale locale() {
        return Locale.forLanguageTag(language().code);
    }
}
