package io.github.dcckaue.focusflow;

import java.util.prefs.Preferences;

/** Local device preferences, independent of productivity records. */
final class MotionSettings {
    enum Level { DESATIVADA, REDUZIDA, EQUILIBRADA, COMPLETA }
    enum Effect { NAVIGATION, CONTROLS, CARDS, TIMER, DASHBOARD, DIALOGS }
    private static final Preferences PREF = Preferences.userNodeForPackage(MotionSettings.class).node("motion");
    static Level level() { try { return Level.valueOf(PREF.get("level", "EQUILIBRADA")); } catch(IllegalArgumentException e) { return Level.EQUILIBRADA; } }
    static boolean selected(Effect e) { return PREF.getBoolean(e.name(), true); }
    static boolean enabled(Effect e) { return level()!=Level.DESATIVADA && selected(e); }
    static boolean decorative(Effect e) { return enabled(e) && level()!=Level.REDUZIDA; }
    static double duration(double ms) { return switch(level()) { case REDUZIDA -> ms*0.55; case COMPLETA -> ms*1.2; default -> ms; }; }
    static void save(Level level, java.util.Map<Effect,Boolean> values) throws java.util.prefs.BackingStoreException { PREF.put("level",level.name()); values.forEach((e,v)->PREF.putBoolean(e.name(),v)); PREF.flush(); }
}
