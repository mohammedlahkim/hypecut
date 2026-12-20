package com.hypecut.stream;

/** What to do by itself when the chat of a stream explodes. The moment is listed in every case. */
public enum MomentAction {
    /** Cut the clip and make its vertical version. */
    VIDEO,
    /** The same, only for the biggest moments. */
    BIG,
    /** Cut the clip; the user decides later which ones become a vertical video. */
    SAVE,
    /** Cut nothing. */
    NONE;

    /** A moment the dashboard calls "viral" (hypeLevel in the frontend). */
    public static final int BIG_SCORE = 75;

    public boolean clips(int score) {
        return this == VIDEO || this == SAVE || this == BIG && score >= BIG_SCORE;
    }
}
