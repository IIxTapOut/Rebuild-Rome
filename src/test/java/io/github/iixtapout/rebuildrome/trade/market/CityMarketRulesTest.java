package io.github.iixtapout.rebuildrome.trade.market;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.iixtapout.rebuildrome.diplomacy.WarSpoils;
import io.github.iixtapout.rebuildrome.industry.IndustryRules;
import io.github.iixtapout.rebuildrome.trade.MarketRules;
import io.github.iixtapout.rebuildrome.trade.MintRules;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The market against everything else that has a price: works, mint, foreign merchants, war (docs/systeme/balance.md). */
class CityMarketRulesTest {
    private static final Path DATA = Path.of("src/main/resources/data/rebuildrome/rebuildrome");

    private static List<JsonObject> read(String dir) throws IOException {
        List<JsonObject> out = new ArrayList<>();
        try (var files = Files.list(DATA.resolve(dir))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) out.add(JsonParser.parseString(Files.readString(p)).getAsJsonObject());
        }
        return out;
    }

    /** Denarii per piece at full price. */
    private static Map<String, Double> prices() throws IOException {
        Map<String, Double> out = new HashMap<>();
        for (var g : read("market")) for (var l : g.getAsJsonArray("lots")) {
            var o = l.getAsJsonObject();
            assertNull(out.put(o.get("item").getAsString(), o.get("price").getAsDouble() / o.get("count").getAsDouble()), "twice on the market: " + o);
        }
        return out;
    }

    @Test void discountsAddUpButNeverGoTooFar() {
        assertEquals(1, CityMarketRules.factor(0, 0, 1), 1e-9);
        assertEquals(0.9 * 0.9, CityMarketRules.factor(10, 0.1, 1), 1e-9);
        assertEquals(0.75, CityMarketRules.factor(30, 0.25, 1), 1e-9);
        assertEquals(0.375, CityMarketRules.factor(30, 0.25, 0.5), 1e-9);
        assertEquals(1, CityMarketRules.cost(1, 1, 0.75));
        assertEquals(6, CityMarketRules.cost(1, 8, 0.75), "small lots get the discount as well");
    }

    @Test void onlyWhatHeCanPayAndStore() {
        assertEquals(8, CityMarketRules.lots(8, 1, 1, 100, 64, 16384));
        assertEquals(3, CityMarketRules.lots(8, 20, 1, 65, 8, 16384));
        assertEquals(2, CityMarketRules.lots(8, 1, 1, 100, 64, 130));
        assertEquals(0, CityMarketRules.lots(8, 20, 1, 19, 8, 16384));
    }

    @Test void everythingTheWorksMakeIsOnTheMarket() throws IOException {
        var p = prices();
        for (var i : read("industries")) for (String item : i.getAsJsonObject("products").keySet())
            if (!item.endsWith("clay_ball") && !item.endsWith("charcoal")) assertTrue(p.containsKey(item), item);
    }

    @Test void goldFromTheMarketIsNothingForTheMint() throws IOException {
        assertTrue(prices().get("minecraft:gold_ingot") * CityMarketRules.LEAST >= MintRules.COINS * 1.24, "buying gold and striking it pays");
    }

    /** Carrying goods from the own market to a foreign merchant brings less in a day than conquering that town once. */
    @Test void warPaysBetterThanCarryingGoodsAround() throws IOException {
        var p = prices();
        for (var c : read("cultures")) {
            if (!c.has("market_buy")) continue;
            for (int tier = 1; tier <= 5; tier++) {
                double gain = 0;
                for (var l : c.getAsJsonArray("market_buy")) {
                    var o = l.getAsJsonObject();
                    Double own = p.get(o.get("item").getAsString());
                    if (own == null) continue;
                    int count = o.get("count").getAsInt();
                    gain += Math.max(0, MarketRules.pay(o.get("price").getAsInt(), 0.85) - own * count * CityMarketRules.LEAST) * MarketRules.dealsPerDay(tier);
                }
                assertTrue(gain < WarSpoils.treasury(tier) / 2.0, "tier " + tier + ": " + gain + " a day by carrying goods, " + c.get("market_buy"));
            }
        }
    }

    /** Finn, 23.12.: war makes rich. A conquest pays the whole legion of that time at least twice and beats a day of all works. */
    @Test void warMakesRich() throws IOException {
        int[] legion = {48, 156, 342, 513, 915};
        for (int tier = 1; tier <= 5; tier++) assertTrue(WarSpoils.treasury(tier) >= 2 * legion[tier - 1], "tier " + tier);
        var p = prices();
        double works = 0;
        for (var i : read("industries")) for (var e : i.getAsJsonObject("products").entrySet())
            works += p.getOrDefault(e.getKey(), 0.0) * IndustryRules.perDay(e.getValue().getAsInt(), 1, 2, 1);
        assertTrue(works > 300 && works < WarSpoils.treasury(3), "a day of all works in a municipium is worth " + works);
        assertEquals(7, WarSpoils.purse(10, 0.99));
        assertEquals(1, WarSpoils.purse(10, 0));
    }
}
