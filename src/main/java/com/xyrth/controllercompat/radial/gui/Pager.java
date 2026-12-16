package com.xyrth.controllercompat.radial.gui;

/** Page arithmetic for the setup screens' paged lists. */
final class Pager {

    int page;
    int perPage = 1;
    int total;

    void set(int total, int perPage) {
        this.total = total;
        this.perPage = Math.max(1, perPage);
        clamp();
    }

    int pages() {
        return Math.max(1, (total + perPage - 1) / perPage);
    }

    int start() {
        return page * perPage;
    }

    int end() {
        return Math.min(total, start() + perPage);
    }

    /** Rows on the current page. */
    int count() {
        return end() - start();
    }

    boolean turn(int delta) {
        int before = page;
        page += delta;
        clamp();
        return page != before;
    }

    void clamp() {
        page = Math.max(0, Math.min(page, pages() - 1));
    }

    String label() {
        return (page + 1) + " / " + pages();
    }
}
