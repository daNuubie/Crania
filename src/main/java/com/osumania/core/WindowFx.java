package com.osumania.core;

import org.lwjgl.glfw.GLFW;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;

/** Fades the whole operating-system window (used by the outro). Silently does nothing where it is not supported. */
public final class WindowFx {
    private static boolean loggedUnsupported;

    private WindowFx() {}

    /** 1 = fully visible, 0 = invisible. Has no effect in fullscreen. */
    public static void setOpacity(float opacity) {
        try {
            if (Gdx.graphics instanceof Lwjgl3Graphics && !Gdx.graphics.isFullscreen()) {
                long handle = ((Lwjgl3Graphics) Gdx.graphics).getWindow().getWindowHandle();
                GLFW.glfwSetWindowOpacity(handle, Math.max(0f, Math.min(1f, opacity)));
            }
        } catch (Throwable t) {
            // not supported on this system
            if (!loggedUnsupported) {
                loggedUnsupported = true;
                Log.info("WindowFx", "Window fade is not supported here (" + t.getClass().getSimpleName() + ")");
            }
        }
    }
}
