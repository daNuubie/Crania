package com.osumania.core;

import com.badlogic.gdx.Gdx;

/** Tiny logging helper. Works before LibGDX has started (and in unit tests), where it prints to the console. */
public final class Log {
    private Log() {}

    /** Something that should have worked but did not. Prints the message and the stack trace. */
    public static void warn(String tag, String message, Throwable t) {
        if (Gdx.app != null) {
            Gdx.app.error(tag, message, t);
        } else {
            System.err.println("[" + tag + "] " + message + ": " + t);
        }
    }

    /** Expected and harmless (an optional library or feature is not there). One line, no stack trace. */
    public static void info(String tag, String message) {
        if (Gdx.app != null) {
            Gdx.app.log(tag, message);
        } else {
            System.out.println("[" + tag + "] " + message);
        }
    }
}
