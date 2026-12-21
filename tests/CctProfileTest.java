package net.basov.whatcoloristhis;

import org.json.JSONException;
import org.json.JSONObject;

public final class CctProfileTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) throws Exception {
        String points = "[[2889,2500],[4450,5000],[5588,7000],[6536,9000]]";
        String json = "{\"type\":\"wcit-cct-profile\",\"version\":1,\"manufacturer\":\"OnePlus\","
                + "\"model\":\"CPH2447\",\"camera\":\"0\",\"physicalCamera\":\"2\",\"points\":" + points + "}";
        CctProfile p = CctProfile.parse(CctProfile.parse(json).encode());
        android.content.SharedPreferences prefs = new android.content.SharedPreferences();
        AppSettings settings = new AppSettings(prefs);
        check(!settings.useProfile());
        settings.saveProfile(p);
        check(new AppSettings(prefs).useProfile());
        settings.enableProfile(false);
        check(!new AppSettings(prefs).useProfile() && new AppSettings(prefs).profile() != null);
        settings.saveProfile(null);
        check(new AppSettings(prefs).profile() == null);
        check(p.matches("OnePlus", "CPH2447", "0", "2"));
        check(!p.matches("OnePlus", "CPH2447", "0", ""));
        check(!p.matches("OnePlus", "CPH2447", "1", "2"));
        check(!p.matches("OnePlus", "Other", "0", "2"));
        check(!p.matches("Other", "CPH2447", "0", "2"));
        check(p.interpolate(2889) == 2500 && p.interpolate(6536) == 9000);
        check(p.interpolate(4450) == 5000 && p.interpolate(5588) == 7000);
        check(p.interpolate(5019) == 6000 && p.interpolate(6062) == 8000);
        check(p.interpolate(2888) == 0 && p.interpolate(6537) == 0);
        for (String bad : new String[]{json + "garbage", new JSONObject(json).put("version", 2).toString(),
                json.replace(points, "[]"), json.replace(points, "[[2000,2400]]"),
                json.replace("2889", "4450"), json.replace("2500", "5000"),
                json.replace("2500", "1499"), json.replace("7000", "8000.5"),
                json.replace("6536", "25001"), json.replace("5000", "7100")}) {
            try { CctProfile.parse(bad); throw new AssertionError(bad); }
            catch (JSONException expected) { }
        }
        System.out.println("CCT profile tests passed.");
    }
}
