package com.spline7.chainlink;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Six recovery words, using the same list and hash strength as the Windows version. No Android code. */
final class Recovery {
    private static final int COUNT = 6, ROUNDS = 300000;
    static final String[] WORDS = ("apple arrow badge baker bamboo banjo barn basket beach bean bear beaver "
            + "bell bench berry bike bird bison blanket boat bonfire book boot bottle "
            + "bread brick bridge broom bucket bunny butter button cabin cactus cake camel "
            + "camera candle canoe canyon carpet carrot castle cedar chair cheese cherry chess "
            + "cider circus cliff clock cloud clover coast cobra cocoa comet cookie copper "
            + "coral cotton cougar cowboy crab crane crayon cricket crown daisy desert dolphin "
            + "donkey dragon drum eagle easel elbow ember falcon fern ferry fiddle field "
            + "flag flute forest fossil fox frog garden garlic geyser ginger glove goat "
            + "gopher grape guitar hammer harbor hawk hazel helmet heron hill honey hornet "
            + "horse igloo island ivy jacket jaguar jelly jungle kayak kettle kite koala "
            + "ladder lagoon lantern lemon lily lion lizard llama lobster magnet mango maple "
            + "marble meadow melon mitten moose moss mountain muffin needle nest noodle oak "
            + "oasis ocean olive onion orange orchid otter owl paddle panda parrot peach "
            + "peanut pearl pebble pelican pencil pepper piano pickle pigeon pillow pine planet "
            + "plum pony popcorn potato puffin pumpkin puzzle quail quilt rabbit radio raft "
            + "rain raven reef ribbon river robin rocket rose saddle salmon sandal scarf "
            + "seal shell shovel silver skunk sled sloth snail socks sparrow spider spoon "
            + "squash squid stable star storm sugar summit sunset swan table taco tiger "
            + "tomato torch tower tractor trail tulip tundra turkey turtle umbrella valley velvet "
            + "violin volcano waffle wagon walnut walrus whale wheat willow window wizard wolf "
            + "yogurt zebra anchor acorn bagel beetle biscuit blossom breeze canary chimney compass "
            + "cupcake dune feather glacier").split(" ");

    private Recovery() {}

    /** The list has exactly 256 words, so each random byte is one fair pick. */
    static String create() {
        byte[] picks = new byte[COUNT];
        new SecureRandom().nextBytes(picks);
        StringBuilder s = new StringBuilder();
        for (byte b : picks) s.append(s.length() == 0 ? "" : " ").append(WORDS[b & 0xff]);
        return s.toString();
    }

    /** Slow on purpose (up to a second or so); call it off the main thread. Returns "salt:hash". */
    static String seal(String words) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return hex(salt) + ":" + hex(derive(words, salt));
    }
    static boolean matches(String words, String sealed) {
        if (sealed == null || sealed.indexOf(':') != 32) return false;
        byte[] salt = new byte[16];
        for (int i = 0; i < 16; i++) salt[i] = (byte) Integer.parseInt(sealed.substring(i * 2, i * 2 + 2), 16);
        return MessageDigest.isEqual(hex(derive(words, salt)).getBytes(), sealed.substring(33).getBytes());
    }

    private static byte[] derive(String words, byte[] salt) {
        String tidy = words.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim();
        // The key spec rejects an empty password; a space can never match real words.
        char[] secret = (tidy.isEmpty() ? " " : tidy).toCharArray();
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(secret, salt, ROUNDS, 256)).getEncoded();
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(Locale.ROOT, "%02x", x));
        return s.toString();
    }
}
