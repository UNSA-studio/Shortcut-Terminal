package unknownsignal.arg.item;

import unknownsignal.arg.ArgBridge;

import java.util.List;

/** Terminal "decode" instruction: Caesar-shift decoder (pairs with the cipher note item). */
public final class CipherTerminal {
    private CipherTerminal() {}

    /**
     * Usage: decode &lt;shift&gt; &lt;ciphertext&gt; — shift is the number the note printed.
     * Also accepts "decode br &lt;text&gt;" to brute-force all 26 shifts.
     */
    public static ArgBridge.Result parse(String rest) {
        if (rest == null || rest.isEmpty()) {
            return new ArgBridge.Result(false, List.of(
                    "ERR: decode <shift> <text> — or: decode br <text> to brute-force"));
        }
        boolean brute = false;
        String body = rest;
        if (body.startsWith("br ")) {
            brute = true;
            body = body.substring(3).trim();
        } else {
            int sp = body.indexOf(' ');
            if (sp < 0) {
                return new ArgBridge.Result(false, List.of("ERR: decode needs <shift> <text>"));
            }
            String shiftTok = body.substring(0, sp);
            body = body.substring(sp + 1);
            int shift;
            try {
                shift = Integer.parseInt(shiftTok);
            } catch (NumberFormatException e) {
                return new ArgBridge.Result(false, List.of("ERR: shift must be a number"));
            }
            return new ArgBridge.Result(true, List.of("[INTO]DECODE:" + apply(body, -shift)));
        }
        List<String> lines = new java.util.ArrayList<>();
        for (int s = 1; s < 26; s++) {
            lines.add(String.format("%2d: %s", s, apply(body, -s)));
        }
        lines.add(0, "[INTO]DECODE:brute force — look for readable English:");
        return new ArgBridge.Result(true, lines);
    }

    /** Applies a Caesar shift; negative shifts decode. */
    private static String apply(String text, int shift) {
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') sb.append((char) ('A' + Math.floorMod(c - 'A' + shift, 26)));
            else if (c >= 'a' && c <= 'z') sb.append((char) ('a' + Math.floorMod(c - 'a' + shift, 26)));
            else sb.append(c);
        }
        return sb.toString();
    }
}