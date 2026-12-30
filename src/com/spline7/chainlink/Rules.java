package com.spline7.chainlink;

import java.util.Collection;
import java.util.Locale;

/** Blocklist rules, matching the Windows version: "site.com" or "site.com/path". No Android code. */
final class Rules {
    private Rules() {}

    /** Returns the tidy form of a blocklist entry, or null if it isn't a usable website. */
    static String normalize(String input) {
        String[] parts = split(input);
        if (parts == null) return null;
        String path = parts[1];
        int cut = path.length();
        while (cut > 0 && (path.charAt(cut - 1) == '/' || path.charAt(cut - 1) == '*')) cut--;
        return parts[0] + path.substring(0, cut);
    }

    /** Returns the entry that blocks this address-bar text, or null. */
    static String match(String address, Collection<String> entries) {
        String[] page = split(address);
        if (page == null) return null;
        for (String entry : entries) {
            int slash = entry.indexOf('/');
            String host = slash < 0 ? entry : entry.substring(0, slash);
            String path = slash < 0 ? "" : entry.substring(slash).toLowerCase(Locale.ROOT);
            if (!page[0].equals(host) && !page[0].endsWith("." + host)) continue;
            String p = page[1].toLowerCase(Locale.ROOT);
            if (path.isEmpty() || p.equals(path) || p.startsWith(path + "/")) return entry;
        }
        return null;
    }

    /**
     * Firefox gives the address only in a spoken description: "title address. hint". Returns the
     * last word before the final ". ", so an address inside a page title is never picked up.
     */
    static String fromDescription(CharSequence description) {
        if (description == null) return null;
        String s = description.toString();
        int end = s.lastIndexOf(". ");
        if (end < 0) return null;   // just the hint: no page is open
        s = s.substring(0, end).trim();
        return s.substring(s.lastIndexOf(' ') + 1);
    }

    /** {host, path} with scheme, www, port, query and fragment dropped; null if not a web address. */
    private static String[] split(String input) {
        if (input == null) return null;
        StringBuilder clean = new StringBuilder();
        for (char c : input.toCharArray()) {
            // Browsers can add invisible direction marks around the address.
            if (Character.getType(c) != Character.FORMAT) clean.append(c);
        }
        String s = clean.toString().trim();
        if (s.isEmpty() || s.length() > 8192) return null;
        int scheme = s.indexOf("://");
        if (scheme >= 0 && s.substring(0, scheme).matches("[a-zA-Z][a-zA-Z0-9+.-]*")) {
            String name = s.substring(0, scheme).toLowerCase(Locale.ROOT);
            if (!name.equals("http") && !name.equals("https")) return null;
            s = s.substring(scheme + 3);
        }
        if (s.startsWith("*.")) s = s.substring(2);
        int end = s.length();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '?' || c == '#') { end = i; break; }
        }
        String host = s.substring(0, end).toLowerCase(Locale.ROOT);
        String path = s.substring(end);
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c == '?' || c == '#') { path = path.substring(0, i); break; }
        }
        host = host.replaceFirst(":[0-9]{1,5}$", "");
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.startsWith("www.") && host.indexOf('.', 4) > 0) host = host.substring(4);
        try { host = java.net.IDN.toASCII(host); } catch (IllegalArgumentException e) { return null; }
        if (!host.matches("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")) return null;
        return new String[] {host, path};
    }
}
