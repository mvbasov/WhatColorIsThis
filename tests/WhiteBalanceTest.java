package net.basov.whatcoloristhis;

import android.graphics.Color;

public final class WhiteBalanceTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static WhiteBalance calibrate(int paper) {
        WhiteBalance wb = new WhiteBalance(false);
        for (int i = 0; i < 4; i++) check(!wb.add(paper));
        check(wb.add(paper));
        return wb;
    }

    public static void main(String[] args) {
        int gray = Color.rgb(180, 180, 180);
        int warm = Color.rgb(200, 180, 160);
        int cool = Color.rgb(160, 180, 200);
        check(calibrate(warm).measured() == warm);
        check(calibrate(gray).apply(warm) == warm);
        check(calibrate(warm).apply(warm) == gray);
        check(calibrate(cool).apply(cool) == gray);
        check(calibrate(warm).apply(Color.rgb(100, 90, 80)) == Color.rgb(90, 90, 90));
        check(calibrate(warm).apply(Color.rgb(0, 40, 250)) == Color.rgb(0, 40, 255));
        for (int bad : new int[]{0xff303030, 0xffffeedd, 0xffcc5555}) {
            WhiteBalance wb = new WhiteBalance(false);
            for (int i = 0; i < 4; i++) check(!wb.add(gray));
            for (int i = 0; i < 6; i++) check(!wb.add(bad));
            check(!wb.add(gray));
        }
        // Alternating exposure used to reset the reference on every frame.
        WhiteBalance varying = new WhiteBalance(false);
        check(varying.failure().contains("No reference samples"));
        int dim = Color.rgb(100, 90, 80);
        for (int i = 0; i < 4; i++) check(!varying.add(i % 2 == 0 ? warm : dim));
        check(varying.add(warm));
        check(varying.apply(warm) == gray);
        WhiteBalance rejected = new WhiteBalance(false);
        check(!rejected.add(0xfffafafa) && rejected.failure().contains("too bright"));
        check(!rejected.add(0xff202020) && rejected.failure().contains("too dark"));
        check(!rejected.add(0xffcc5555) && rejected.failure().contains("color cast"));
        check(!rejected.add(gray) && rejected.failure().contains("stable"));
        int darkGrey = Color.rgb(60, 54, 48);
        WhiteBalance card = new WhiteBalance(true);
        for (int i = 0; i < 4; i++) check(!card.add(darkGrey));
        check(card.add(darkGrey));
        check(card.apply(darkGrey) == Color.rgb(54, 54, 54));
        WhiteBalance white = new WhiteBalance(false);
        check(!white.add(darkGrey) && white.failure().contains("too dark"));
        WhiteBalance limits = new WhiteBalance(true);
        check(!limits.add(0xff272727) && limits.failure().contains("too dark"));
        check(!limits.add(0xfffafafa) && limits.failure().contains("too bright"));
        WhiteBalance moving = new WhiteBalance(false);
        for (int i = 0; i < 10; i++) check(!moving.add(i % 2 == 0 ? warm : cool));
        for (int i = 0; i < 3; i++) check(!moving.add(cool));
        check(moving.add(cool));
        System.out.println("White balance tests passed.");
    }
}
