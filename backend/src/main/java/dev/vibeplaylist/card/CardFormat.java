package dev.vibeplaylist.card;

/** The two shapes of card. */
public enum CardFormat {

    /** Instagram story, 9:16. */
    STORY(1080, 1920),
    /** Link preview in WhatsApp and friends, the standard Open Graph 1.91:1. */
    PREVIEW(1200, 630);

    final int width;
    final int height;

    CardFormat(int width, int height) {
        this.width = width;
        this.height = height;
    }
}
