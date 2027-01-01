package org.teavm.classlib.impl.tz;

import org.teavm.jso.JSBody;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ersetzt die gleichnamige Klasse von TeaVM 0.14.1. Deren Tabellen liefern falsche Abstände, in Deutschland fehlte
 * die Sommerzeit. Der Browser kennt alle Zeitzonen selbst, deshalb fragt diese Klasse ihn.
 */
public final class DateTimeZoneProvider {
    private static final Map<String, DateTimeZone> ZONES = new HashMap<>();

    /** Umbenannte und ältere Namen, die der Browser kennt, aber nicht aufzählt. */
    private static final String MORE = "Africa/Asmara Africa/Timbuktu America/Argentina/Buenos_Aires America/Argentina/Catamarca America/Argentina/ComodRivadavia "
            + "America/Argentina/Cordoba America/Argentina/Jujuy America/Argentina/Mendoza America/Atikokan America/Atka America/Ensenada "
            + "America/Fort_Wayne America/Indiana/Indianapolis America/Kentucky/Louisville America/Knox_IN America/Montreal America/Nipigon "
            + "America/Nuuk America/Pangnirtung America/Porto_Acre America/Rainy_River America/Rosario America/Santa_Isabel America/Shiprock "
            + "America/Thunder_Bay America/Virgin America/Yellowknife Antarctica/South_Pole Asia/Ashkhabad Asia/Choibalsan Asia/Chongqing "
            + "Asia/Chungking Asia/Dacca Asia/Harbin Asia/Ho_Chi_Minh Asia/Istanbul Asia/Kashgar Asia/Kathmandu Asia/Kolkata Asia/Macao Asia/Tel_Aviv "
            + "Asia/Thimbu Asia/Ujung_Pandang Asia/Ulan_Bator Asia/Yangon Atlantic/Faroe Atlantic/Jan_Mayen Australia/ACT Australia/Canberra "
            + "Australia/Currie Australia/LHI Australia/NSW Australia/North Australia/Queensland Australia/South Australia/Tasmania Australia/Victoria "
            + "Australia/West Australia/Yancowinna Brazil/Acre Brazil/DeNoronha Brazil/East Brazil/West CET CST6CDT Canada/Atlantic Canada/Central "
            + "Canada/Eastern Canada/Mountain Canada/Newfoundland Canada/Pacific Canada/Saskatchewan Canada/Yukon Chile/Continental Chile/EasterIsland "
            + "Cuba EET EST5EDT Egypt Eire Etc/GMT Etc/Greenwich Etc/UCT Etc/UTC Etc/Universal Etc/Zulu Europe/Belfast Europe/Kyiv Europe/Nicosia "
            + "Europe/Tiraspol Europe/Uzhgorod Europe/Zaporozhye GB GB-Eire GMT0 Greenwich Hongkong Iceland Iran Israel Jamaica Japan Kwajalein Libya "
            + "MET MST7MDT Mexico/BajaNorte Mexico/BajaSur Mexico/General NZ NZ-CHAT Navajo PRC PST8PDT Pacific/Chuuk Pacific/Johnston Pacific/Kanton "
            + "Pacific/Pohnpei Pacific/Samoa Pacific/Yap Poland Portugal ROK Singapore Turkey UCT US/Alaska US/Aleutian US/Arizona US/Central "
            + "US/East-Indiana US/Eastern US/Hawaii US/Indiana-Starke US/Michigan US/Mountain US/Pacific US/Samoa Universal W-SU WET Zulu";

    private DateTimeZoneProvider() {}

    public static DateTimeZone getTimeZone(String id) {
        DateTimeZone z = ZONES.get(id);
        if (z == null && known(id)) ZONES.put(id, z = new Zone(id));
        return z;
    }

    public static String[] getIds() {
        Set<String> all = new LinkedHashSet<>(List.of(ids().split(" ")));
        for (String id : MORE.split(" ")) all.add(id);
        all.add(own());
        return all.toArray(new String[0]);
    }

    public static DateTimeZone detectTimezone() {
        DateTimeZone z = getTimeZone(own());
        return z == null ? getTimeZone("UTC") : z;
    }

    private static final class Zone extends DateTimeZone {
        /** Von 1950 bis 2100, davor und danach gilt der nächste bekannte Abstand. Kein Land stellt öfter als alle zwei Wochen um. */
        private static final double FROM = -631152000000.0, TO = 4102444800000.0, STEP = 14 * 86400000.0;
        private double[] change;
        private int[] offset;

        Zone(String id) {
            super(id);
        }

        private void fill() {
            if (change != null) return;
            List<Double> at = new ArrayList<>();
            List<Integer> to = new ArrayList<>();
            String id = getID();
            int last = offset(id, FROM);
            at.add(FROM);
            to.add(last);
            for (double t = FROM; t < TO; t += STEP) {
                int next = offset(id, t + STEP);
                if (next == last) continue;
                double a = t, b = t + STEP;
                while (b - a > 1000) {
                    double m = Math.floor((a + b) / 2000) * 1000;
                    if (m <= a) break;
                    if (offset(id, m) == last) a = m;
                    else b = m;
                }
                at.add(b);
                to.add(next);
                last = next;
            }
            offset = new int[to.size()];
            double[] x = new double[at.size()];
            for (int i = 0; i < x.length; i++) {
                x[i] = at.get(i);
                offset[i] = to.get(i);
            }
            change = x;
        }

        private int index(long t) {
            fill();
            int a = 0, b = change.length - 1;
            while (a < b) {
                int m = (a + b + 1) / 2;
                if (change[m] <= t) a = m;
                else b = m - 1;
            }
            return a;
        }

        @Override
        public int getOffset(long t) {
            int i = index(t);
            return offset[i];
        }

        /** Winterzeit: der kleinere Abstand aus dem halben Jahr davor und danach. */
        @Override
        public int getStandardOffset(long t) {
            long half = 182L * 86400000;
            return Math.min(getOffset(t), Math.min(getOffset(t - half), getOffset(t + half)));
        }

        @Override
        public boolean isFixed() {
            fill();
            return change.length == 1;
        }

        @Override
        public long nextTransition(long t) {
            int i = index(t) + 1;
            return i < change.length ? (long) change[i] : t;
        }

        @Override
        public long previousTransition(long t) {
            int i = index(t);
            return i > 0 ? (long) change[i] - 1 : t;
        }

        @Override
        public ZoneRules asZoneRules() {
            fill();
            if (change.length == 1) return ZoneRules.of(ZoneOffset.ofTotalSeconds(offset[0] / 1000));
            List<ZoneOffsetTransition> l = new ArrayList<>();
            for (int i = 1; i < change.length; i++) {
                ZoneOffset a = ZoneOffset.ofTotalSeconds(offset[i - 1] / 1000), b = ZoneOffset.ofTotalSeconds(offset[i] / 1000);
                l.add(ZoneOffsetTransition.of(LocalDateTime.ofEpochSecond((long) (change[i] / 1000), 0, a), a, b));
            }
            return ZoneRules.of(ZoneOffset.ofTotalSeconds(getStandardOffset(System.currentTimeMillis()) / 1000), ZoneOffset.ofTotalSeconds(offset[0] / 1000),
                    Collections.emptyList(), l, Collections.emptyList());
        }
    }

    @JSBody(script = "try { return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'; } catch (e) { return 'UTC'; }")
    private static native String own();

    @JSBody(script = "try { return Intl.supportedValuesOf('timeZone').concat(['UTC', 'GMT']).join(' '); } catch (e) { return 'UTC GMT Europe/Berlin Europe/Vienna Europe/Zurich'; }")
    private static native String ids();

    @JSBody(params = "id", script = "try { new Intl.DateTimeFormat('en-US', {timeZone: id}); return /^[A-Za-z]/.test(id); } catch (e) { return false; }")
    private static native boolean known(String id);

    /** Abstand zu UTC in Millisekunden. */
    @JSBody(params = {"id", "t"}, script = "var c = window.zoneFormats || (window.zoneFormats = {});"
            + "if (id === 'UTC' || id === 'GMT') return 0;"
            + "var f = c[id] || (c[id] = new Intl.DateTimeFormat('en-US', {timeZone: id, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric'}));"
            + "var p = f.format(new Date(t)).match(/\\d+/g);"
            + "return Math.round((Date.UTC(+p[2], p[0] - 1, +p[1], p[3] % 24, +p[4], +p[5]) - Math.floor(t / 1000) * 1000));")
    private static native int offset(String id, double t);
}
