package dev.aac.api;

/**
 * A mapping namespace: how the client's classes/members are named inside the running JVM.
 */
public enum Namespace {
    /** Packaged obfuscated names as used by vanilla / OptiFine 1.8.9 jars (e.g. {@code ave}). */
    OBF,
    /** Forge / LaunchWrapper runtime names (SRG, e.g. {@code func_71407_l}). */
    SRG,
    /** CheatBreaker's own obfuscated names (e.g. {@code IllIlIIllIIIlllIlIlIlIlll}). */
    CB,
    /** Loose/pre-remapped Forge development names. */
    NAMED
}
