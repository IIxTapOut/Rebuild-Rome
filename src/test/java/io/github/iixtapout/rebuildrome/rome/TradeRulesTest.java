package io.github.iixtapout.rebuildrome.rome;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import io.github.iixtapout.rebuildrome.rome.trade.TradeRules;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TradeRulesTest {
    private static JsonArray wares() throws Exception {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/rebuildrome/rebuildrome/exchange/wares.json"))).getAsJsonObject().getAsJsonArray("wares");
    }

    @Test
    void prices_wander_but_come_home() {
        Random r = new Random(3);
        double m = 0, sum = 0, least = 9, most = 0;
        for (int d = 0; d < 5000; d++) {
            m = TradeRules.mood(m, 0.1, r.nextGaussian());
            double p = TradeRules.price(10, m, 0, 0);
            sum += p;
            least = Math.min(least, p);
            most = Math.max(most, p);
        }
        assertEquals(10, sum / 5000, 0.5);
        assertTrue(least > 6 && least < 8.5 && most < 16 && most > 11.5, least + " " + most);
    }

    @Test
    void selling_a_lot_ruins_the_price_and_buying_back_never_pays() {
        int one = TradeRules.sale(17, 0, 0, 0, 1, 1), ten = TradeRules.sale(17, 0, 0, 0, 10, 1);
        assertTrue(ten < one * 9 && ten > one * 5, one + " " + ten);
        for (double glut : new double[]{-0.4, 0, 0.6}) for (int n = 1; n < 12; n++) for (boolean day : new boolean[]{false, true}) {
            int cost = TradeRules.purchase(9, 0.1, 0, glut, n, TradeRules.spread(day, true), 1);
            assertTrue(TradeRules.sale(9, 0.1, 0, glut - n * 0.055, n, 1) <= cost, "bought and sold at once: " + n + " at " + glut);
        }
    }

    /** Whoever sells every day what he can finds the market full: income stays below that of a conquest, and no better than what the capital earns in peace. */
    @Test
    void trade_every_day_is_a_good_income_not_a_mine() throws Exception {
        double day = 0;
        for (var e : wares()) {
            double base = e.getAsJsonObject().get("base").getAsDouble(), best = 0;
            for (int n = 1; n <= 8; n++) {
                double glut = 0;
                int got = 0;
                for (int d = 0; d < 40; d++) { got = TradeRules.sale(base, 0, 0, glut, n, 1); glut = (glut + n * 0.055) * 0.72; }
                best = Math.max(best, got);
            }
            day += best;
        }
        assertTrue(day > 120 && day < 420, "all wares, every day: " + day);
    }

    /** What the own market sells must not be worth carrying to Rome on an ordinary day. */
    @Test
    void no_profit_on_goods_of_the_own_market_on_an_ordinary_day() throws Exception {
        java.util.Map<String, Double> cost = new java.util.HashMap<>();
        for (String f : new String[]{"stone", "clay_and_wood", "metal", "provisions"})
            for (var l : JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/rebuildrome/rebuildrome/market/" + f + ".json"))).getAsJsonObject().getAsJsonArray("lots")) {
                var o = l.getAsJsonObject();
                cost.put(o.get("item").getAsString(), o.get("price").getAsDouble() / o.get("count").getAsInt());
            }
        for (var e : wares()) {
            var o = e.getAsJsonObject();
            Double c = cost.get(o.get("item").getAsString());
            if (c != null) assertTrue(o.get("base").getAsDouble() <= c * o.get("pack").getAsInt() * 1.0001, o.get("id") + ": Rome pays " + o.get("base") + ", the market takes " + c * o.get("pack").getAsInt());
        }
    }

    @Test
    void freight_guards_and_customers() {
        assertEquals(0, TradeRules.freight(0, 1000, 0));
        assertEquals(5, TradeRules.freight(8, 1000, 0));
        assertEquals(10 + 8, TradeRules.freight(9, 1000, 2));
        assertEquals(0, TradeRules.risk(0, 0));
        assertTrue(TradeRules.risk(2, 0) > 0.4 && TradeRules.risk(1, 4) < 0.06);
        for (double d = 0; d <= 1; d += 0.25) assertTrue(TradeRules.reward(10, 5, d) > 60 && TradeRules.reward(10, 5, d) < 85);
    }
}
