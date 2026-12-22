package io.github.iixtapout.rebuildrome.trade;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the real price lists: no way to make money by standing at one merchant. */
class MarketRulesTest {
    private static final Path DATA = Path.of("src/main/resources/data/rebuildrome");
    /** Own province (0.75) with every trade building and office. */
    private static final double BEST = 0.75 * 0.85;

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    /** Price per piece of everything in a list at a factor. */
    private static Map<String, Double> prices(JsonObject culture, String list, double factor) {
        Map<String, Double> out = new HashMap<>();
        if (culture.has(list)) for (var e : culture.getAsJsonArray(list)) {
            var lot = e.getAsJsonObject();
            int base = lot.get("price").getAsInt();
            int coins = list.equals("market_sell") ? MarketRules.price(base, factor) : MarketRules.pay(base, factor);
            out.put(lot.get("item").getAsString(), coins / lot.get("count").getAsDouble());
        }
        return out;
    }

    @Test
    void stockGrowsWithTheTown() {
        assertEquals(4, MarketRules.dealsPerDay(1));
        assertEquals(12, MarketRules.dealsPerDay(5));
    }

    @Test
    void noMerchantBuysDearerThanHeSells() throws IOException {
        try (var files = Files.list(DATA.resolve("rebuildrome/cultures"))) {
            for (Path p : files.toList()) {
                var c = read(p);
                for (double f : new double[]{1, 0.85, 0.75, BEST}) {
                    var sells = prices(c, "market_sell", f);
                    prices(c, "market_buy", f).forEach((item, pay) -> assertFalse(sells.containsKey(item) && sells.get(item) < pay, p.getFileName() + " " + item));
                }
            }
        }
    }

    @Test
    void mintingIsNoGoldmine() throws IOException {
        var recipe = read(DATA.resolve("recipe/denarius.json"));
        double coins = recipe.getAsJsonObject("result").get("count").getAsDouble();
        double iron = 99, nugget = 99, sold = 99, soldGold = 0;
        try (var files = Files.list(DATA.resolve("rebuildrome/cultures"))) {
            for (Path p : files.toList()) {
                var c = read(p);
                var sells = prices(c, "market_sell", BEST);
                iron = Math.min(iron, sells.getOrDefault("minecraft:iron_ingot", 99.0));
                nugget = Math.min(nugget, Math.min(sells.getOrDefault("minecraft:gold_nugget", 99.0), sells.getOrDefault("minecraft:gold_ingot", 999.0) / 9));
                soldGold = Math.max(soldGold, prices(c, "market_buy", 1).getOrDefault("minecraft:gold_ingot", 0.0));
                sold = Math.min(sold, prices(c, "market_buy", 1).getOrDefault("minecraft:iron_ingot", 99.0));
            }
        }
        assertTrue(iron + nugget >= coins, "metal bought even at the best price is not worth minting: " + (iron + nugget));
        assertTrue(nugget * 9 >= MintRules.COINS, "gold bought for the mint: " + nugget * 9 + " denarii an ingot");
        assertTrue(soldGold < MintRules.COINS, "striking the own gold pays better than selling it: " + soldGold);
        assertTrue(sold > coins, "selling iron pays better than minting it: " + sold);
    }
}
