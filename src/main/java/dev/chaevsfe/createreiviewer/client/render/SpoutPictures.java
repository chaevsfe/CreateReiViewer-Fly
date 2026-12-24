package dev.chaevsfe.createreiviewer.client.render;

public final class SpoutPictures {
    private static final int TEXTURES = 16;

    private static int next;

    private SpoutPictures() {
    }

    public static int nextId() {
        next = (next + 1) % TEXTURES;
        return next;
    }
}
