package com.bannerclaim;
/** Production battlefield commander is active unless explicitly opted out.
 * The in-game admin commander toggle still applies to the current session. */
final class CommanderDefaultsV8 {
    private CommanderDefaultsV8() {}
    static boolean enabled() {
        String setting = System.getProperty("realmforge.battlefieldCommander");
        return setting == null || !(setting.equalsIgnoreCase("false") ||
                setting.equalsIgnoreCase("off") || setting.equals("0"));
    }
}
