package com.pockyl.handson_vanilla.client;

import com.pockyl.handson_vanilla.Clamp;

/**
 * Which page a turn of the lectern's book asks for. The book shows two pages, the lectern keeps one of them, and a comparator
 * reads that one: a turn asks for the left page of the spread it opens.
 */
public final class LecternPages {
    private LecternPages() {
    }

    /** Spreads of a book of {@code pages} pages (at least one). */
    public static int spreads(int pages) {
        return (pages + 1) / 2;
    }

    /**
     * The page asked for by turning {@code by} spreads on (back when negative) from {@code spread}. Turning on past the last spread
     * asks for the last page and back past the first for the first one: a book of an even number of pages ends on a right page, and
     * the comparator is at full strength only there.
     */
    public static int turned(int spread, int by, int pages) {
        int to = spread + by;
        return to >= spreads(pages) ? pages - 1 : 2 * Math.max(0, to);
    }

    /** The page as the server's menu keeps it within the book. */
    public static int within(int page, int pages) {
        return Clamp.clamp(page, 0, pages - 1);
    }
}
