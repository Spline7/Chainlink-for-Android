package com.spline7.chainlink;

import java.util.Arrays;
import java.util.List;

public class RulesTest {
    static int n;
    static void eq(Object want, Object got) {
        n++;
        if (want == null ? got != null : !want.equals(got)) throw new AssertionError("wanted " + want + ", got " + got);
    }
    public static void main(String[] a) {
        eq("mangadex.org", Rules.normalize(" https://www.MangaDex.org/ "));
        eq("mangadex.org", Rules.normalize("*.mangadex.org/*"));
        eq("youtube.com/shorts", Rules.normalize("youtube.com/shorts/?x=1"));
        for (String bad : new String[] {"", "manga", "file:///x", "a b.com", "javascript:alert(1)", "-x.com", "a..com"})
            eq(null, Rules.normalize(bad));
        List<String> l = Arrays.asList("mangadex.org", "youtube.com/shorts");
        for (String hit : new String[] {"mangadex.org", "mangadex.org/title/abc?tab=art", "https://api.mangadex.org",
                "\u200emangadex.org/", "mangadex.org:443/x", "www.mangadex.org"}) eq("mangadex.org", Rules.match(hit, l));
        eq("youtube.com/shorts", Rules.match("m.youtube.com/shorts/abc", l));
        for (String miss : new String[] {null, "", "Search or type URL", "notmangadex.org", "mangadex.org.evil.com",
                "google.com/search?q=mangadex.org", "youtube.com/shortsfoo", "youtube.com/watch?v=1", "mangadex",
                "mangadex.org reviews"}) eq(null, Rules.match(miss, l));
        String hint = ". Search or enter address";
        eq("mangadex.org", Rules.match(Rules.fromDescription(" mangadex.org" + hint), l));
        eq("mangadex.org", Rules.match(Rules.fromDescription("Vol. 1 - MangaDex mangadex.org/title/a.b" + hint), l));
        eq("mangadex.org", Rules.match(Rules.fromDescription("Entering text in mangadex.org. Double tap to stop"), l));
        eq("youtube.com/shorts", Rules.match(Rules.fromDescription(" m.youtube.com/shorts/x" + hint), l));
        eq(null, Rules.match(Rules.fromDescription("Is mangadex.org down? example.com" + hint), l));
        eq(null, Rules.match(Rules.fromDescription("Search or enter address"), l));
        eq(null, Rules.match(Rules.fromDescription(null), l));
        System.out.println(n + " checks passed");
    }
}
