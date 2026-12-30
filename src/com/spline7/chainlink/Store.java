package com.spline7.chainlink;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

/** Saved state: the blocklist, a salted hash of the Brick's tag ID, the recovery words, and whether the phone is linked. */
final class Store {
    private final SharedPreferences prefs;

    Store(Context c) { prefs = c.getSharedPreferences("chainlink", Context.MODE_PRIVATE); }

    Set<String> sites() {
        return new TreeSet<String>(prefs.getStringSet("sites", Collections.singleton("mangadex.org")));
    }
    void saveSites(Set<String> sites) {
        prefs.edit().putStringSet("sites", new HashSet<String>(sites)).apply();
    }

    boolean paired() { return prefs.contains("key"); }
    void pair(byte[] id) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        prefs.edit().putString("salt", Recovery.hex(salt)).putString("key", hash(Recovery.hex(salt), id)).apply();
    }
    void unpair() { prefs.edit().remove("salt").remove("key").apply(); }
    boolean isKey(byte[] id) {
        return paired() && hash(prefs.getString("salt", ""), id).equals(prefs.getString("key", ""));
    }

    boolean linked() { return prefs.getBoolean("linked", false); }
    void setLinked(boolean on) { prefs.edit().putBoolean("linked", on).commit(); }

    /** New words stay readable only until you confirm they've been sent; then just the hash is kept. */
    String pendingWords() { return prefs.getString("pendingWords", null); }
    void newWords() { prefs.edit().putString("pendingWords", Recovery.create()).commit(); }
    void confirmWords(String sealed) {
        prefs.edit().putString("recovery", sealed).remove("pendingWords").remove("misses").commit();
    }
    boolean hasWords() { return prefs.contains("recovery") && !prefs.contains("pendingWords"); }
    String recovery() { return prefs.getString("recovery", null); }

    /** Each wrong guess adds 5 seconds to the wait, up to a minute. */
    void missed() {
        int misses = prefs.getInt("misses", 0) + 1;
        prefs.edit().putInt("misses", misses).putLong("missedAt", System.currentTimeMillis()).commit();
    }
    long waitSeconds() {
        long since = (System.currentTimeMillis() - prefs.getLong("missedAt", 0)) / 1000;
        long wait = Math.min(60, prefs.getInt("misses", 0) * 5);
        return since < 0 ? wait : Math.max(0, wait - since);
    }

    /** After an emergency release: unlinked, with no key or words left. The blocklist stays. */
    void reset() {
        prefs.edit().remove("linked").remove("salt").remove("key").remove("recovery")
                .remove("pendingWords").remove("misses").commit();
    }

    private static String hash(String salt, byte[] id) {
        try {
            return Recovery.hex(MessageDigest.getInstance("SHA-256").digest((salt + Recovery.hex(id)).getBytes("UTF-8")));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
