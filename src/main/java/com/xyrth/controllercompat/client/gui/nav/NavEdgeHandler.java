package com.xyrth.controllercompat.client.gui.nav;

/**
 * A screen with a paged list implements this so the controller highlight turns the page when it moves past the
 * first or last row, instead of leaving the list.
 */
public interface NavEdgeHandler {

    /**
     * The highlight at GUI point {@code x,y} is about to move in direction {@code dx,dy}.
     *
     * @return the GUI point to highlight instead (after turning a page), or null to move normally
     */
    int[] navigateBeyond(int x, int y, int dx, int dy);
}
