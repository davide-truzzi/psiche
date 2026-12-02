package it.infog.psiche.settings.model.enums;

/**
 * How the window looks around the page: the night desk it has always been, a light desk, or whichever of the two the
 * desktop is set to; each also with high contrast, its borders and grey text stronger, for a dim screen or weak sight.
 * The first two keep the names they were saved under before the light ones came. System is the default.
 */
public enum WindowTheme {

    DEFAULT("Dark"),
    HIGH_CONTRAST("Dark, high contrast"),
    LIGHT("Light"),
    LIGHT_HIGH_CONTRAST("Light, high contrast"),
    SYSTEM("System"),
    SYSTEM_HIGH_CONTRAST("System, high contrast");

    private final String label;

    WindowTheme(String label) {

        this.label = label;
    }

    /** The name the author picks the theme by. */
    public String label() {

        return label;
    }
}
