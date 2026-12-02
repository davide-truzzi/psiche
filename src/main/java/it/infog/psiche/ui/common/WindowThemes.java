package it.infog.psiche.ui.common;

import it.infog.psiche.settings.model.enums.WindowTheme;

import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.scene.Scene;

import java.util.List;

/**
 * Puts a window theme into effect: a theme other than Dark is one or more stylesheets loaded after writer.css, which
 * name some of its colours anew and change a few rules. The light high-contrast theme takes high-contrast.css's rules
 * too, then renames its colours for a light desk. A System theme is the light or the dark one, as the desktop is set;
 * a desktop that tells nothing counts as light, as JavaFX, browsers and desktops take "no preference". Dialogs take
 * the window's stylesheets as they open.
 */
public final class WindowThemes {

    private static final String UI_FOLDER = "/it/infog/psiche/ui/";
    private static final String LIGHT = resource("light.css");
    private static final String HIGH_CONTRAST = resource("high-contrast.css");
    private static final String LIGHT_HIGH_CONTRAST = resource("light-high-contrast.css");
    private static final List<String> ALL = List.of(LIGHT, HIGH_CONTRAST, LIGHT_HIGH_CONTRAST);

    private WindowThemes() {
    }

    /**
     * Shows {@code scene} in {@code theme}, in place of the theme it had. Changing its stylesheets restyles the whole
     * window, so they are left alone if it has the theme already.
     *
     * @return true if the stylesheets changed
     */
    public static boolean apply(Scene scene, WindowTheme theme) {

        List<String> wanted = stylesheets(theme);
        if (scene.getStylesheets().stream().filter(ALL::contains).toList().equals(wanted))
            return false;

        scene.getStylesheets().removeAll(ALL);
        scene.getStylesheets().addAll(wanted);
        return true;
    }

    /** The stylesheets that load after writer.css for {@code theme}, in order; none for the dark default. */
    private static List<String> stylesheets(WindowTheme theme) {

        return switch (theme) {
            case DEFAULT -> List.of();
            case HIGH_CONTRAST -> List.of(HIGH_CONTRAST);
            case LIGHT -> List.of(LIGHT);
            case LIGHT_HIGH_CONTRAST -> List.of(LIGHT, HIGH_CONTRAST, LIGHT_HIGH_CONTRAST);
            case SYSTEM -> stylesheets(desktopIsDark() ? WindowTheme.DEFAULT : WindowTheme.LIGHT);
            case SYSTEM_HIGH_CONTRAST ->
                    stylesheets(desktopIsDark() ? WindowTheme.HIGH_CONTRAST : WindowTheme.LIGHT_HIGH_CONTRAST);
        };
    }

    private static boolean desktopIsDark() {

        return Platform.getPreferences().getColorScheme() == ColorScheme.DARK;
    }

    private static String resource(String name) {

        return WindowThemes.class.getResource(UI_FOLDER + name).toExternalForm();
    }
}
