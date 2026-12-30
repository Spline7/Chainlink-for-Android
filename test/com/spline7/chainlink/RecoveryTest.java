package com.spline7.chainlink;

import java.util.Arrays;
import java.util.HashSet;

public class RecoveryTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    public static void main(String[] a) {
        check(new HashSet<String>(Arrays.asList(Recovery.WORDS)).size() == 256, "256 different words");
        String words = Recovery.create(), sealed = Recovery.seal(words);
        check(words.split(" ").length == 6, "six words");
        check(!sealed.contains(words), "words are not stored");
        check(Recovery.matches(words, sealed), "right words");
        check(Recovery.matches("  " + words.toUpperCase().replace(" ", ",  ") + "\n", sealed), "untidy typing");
        check(!Recovery.matches(words + " extra", sealed), "extra word");
        check(!Recovery.matches(words.substring(words.indexOf(' ') + 1), sealed), "missing word");
        check(!Recovery.matches("", sealed), "empty");
        check(!Recovery.matches(words, null), "no words set");
        System.out.println("Recovery checks passed");
    }
}
