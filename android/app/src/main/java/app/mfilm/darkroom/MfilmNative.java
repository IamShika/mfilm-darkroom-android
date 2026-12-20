package app.mfilm.darkroom;

/** The open M-Film darkroom (the camera's own engine) through JNI. */
final class MfilmNative {
    static {
        System.loadLibrary("mfilmdarkroom");
    }

    private MfilmNative() {}

    /** Loads the 68 films from FOSFILMS.BIN. Returns the count, or -1. */
    static native int loadFilms(String path);

    /** The folder of LOOKnn.LUT film colour tables. */
    static native void setTables(String dir);

    /** "brand|name|iso|process|group|key" for the i-th film on the shelf. */
    static native String filmInfo(int i);

    /** "desc|shortname|grain|punch|colour|warmth" for the i-th film: what the shelf shows. */
    static native String filmDetail(int i);

    static native String lastError();

    static native String version();

    /**
     * Develop one CR2 into a JPEG (or a lossless PNG).
     *
     * @param film    index on the shelf
     * @param size    0 = the screen's print, 1 = medium (a third of the sensor), 2 = large (half),
     *                3 = full (all of it: 5184 x 3456 from a 24 MP frame)
     * @param stamp   1 to print the date in the corner
     * @param shadows 0..100: lift the dark end of the print
     * @param style   0 off, 1 bloom, 2 diffusion, 3 halation, 4 motion, 5 streak
     * @param amount  0..100: how much glow lands on the print
     * @param range   0..100: how far down the tones it is gathered from
     * @param spread  0..100: how far it reaches
     * @param warmth  -100..100: its tint, blue to amber
     * @param grain   0..200: the stock's grain on the print, 100 is its own
     * @param noFilm  1 to take the film's look off (preview only): the frame's own colours
     * @param quality the JPEG's quality, 1..100 (no effect on a PNG)
     * @param png     1 to write a lossless PNG at outPath instead of a JPEG
     * @param when    "2026-10-22 17:45" for the EXIF, or ""
     * @return 0 when the print is written, -1 otherwise (see lastError)
     */
    static native int develop(String cr2, String outPath, int film, int size, int stamp,
                              int shadows, int style, int amount, int range, int spread, int warmth,
                              int grain, int exposure, int contrast, int highlights,
                              int blacks, int whites, int vibrance, int bw,
                              int noFilm, int quality, int png, String when, Progress progress);

    /**
     * Develop a picture that is not a CR2 -- an image, or the preview a RAW of
     * another make carries -- into a JPEG. pixels is ARGB, w x h, as
     * Bitmap.getPixels gives them.
     */
    static native int developImage(int[] pixels, int w, int h, String outPath, int film, int size,
                                   int stamp, int shadows, int style, int amount, int range,
                                   int spread, int warmth, int grain,
                                   int exposure, int contrast, int highlights,
                                   int blacks, int whites, int vibrance, int bw,
                                   int noFilm, int quality, int png, String when, Progress progress);

    /**
     * Keep a CR2 decoded for the next previews, keyed by key (the app's own
     * name for the file it copied out of its URI). The RAW is most of a
     * develop, so the sliders then redraw the frame from it instead of
     * reading them again. 0 when it is kept and ready, -1 otherwise.
     */
    static native int previewOpen(String cr2, int film, String when, String key);

    /** The same for a picture (ARGB pixels): they are only needed the first time. */
    static native int previewOpenImage(int[] pixels, int w, int h, int film, String when, String key);

    /** 1 when this key is the frame the preview has kept. */
    static native int previewCached(String key);

    /** Draw the kept frame with the knobs on screen, into jpeg. 0 when written. */
    static native int previewRender(int film, int filmOn, int shadows, int style, int amount, int range,
                                    int spread, int warmth, int grain,
                                    int exposure, int contrast, int highlights,
                                    int blacks, int whites, int vibrance, int bw,
                                    int stamp, String jpeg);

    /**
     * Motion and streak's shape for every develop and preview after this:
     * direction -180..180 degrees (clockwise positive, as Lightroom's),
     * softness 0..100 (a fine line to a haze).
     */
    static native void glowShape(int direction, int softness);

    /** Stop the develop in progress: it ends at its next step (STOP button). */
    static native void stop();

    /** Let the kept frame go (before a batch, or when the app is done). */
    static native void previewClose();

    interface Progress {
        /** 0..1000 while the frame develops. */
        void onProgress(int permille);
    }
}
