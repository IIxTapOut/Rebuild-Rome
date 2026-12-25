package io.github.iixtapout.rebuildrome.city.plan;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plans cities on many pieces of ground, prints the figures of each and draws the maps (docs/systeme/stadtplaner.md):
 * {@code java … CityBench <dir with .hmap files> <output dir> [name filter]}. Used by hand; {@link CityPlannerTest} checks the rules.
 */
public final class CityBench {
    private static final int S = 3;

    public static void main(String[] a) throws IOException {
        Map<String, CityMap> lands = new LinkedHashMap<>(Lands.madeUp());
        File[] files = new File(a[0]).listFiles((d, n) -> n.endsWith(".hmap"));
        if (files != null) {
            java.util.Arrays.sort(files);
            for (File f : files) lands.put("real_" + f.getName().replace(".hmap", ""), Lands.read(Files.newInputStream(f.toPath())));
        }
        files = new File(a[0]).listFiles((d, n) -> n.endsWith(".survey"));
        if (files != null) for (File f : files) lands.put("game_" + f.getName().replace(".survey", ""), Lands.survey(Files.newInputStream(f.toPath())));
        Path out = Path.of(a[1]);
        Files.createDirectories(out);
        int sound = 0, all = 0;
        double used = 0, earth = 0;
        for (var e : lands.entrySet()) {
            if (a.length > 2 && !e.getKey().matches(a[2])) continue;
            long t = System.nanoTime();
            int mid = e.getValue().w / 2, radius = e.getKey().startsWith("game_") ? mid - 62 : 150;
            boolean rome = Boolean.getBoolean("rome");
            CityPlan p = rome ? CityPlanner.plan(e.getValue(), mid, mid, Program.rome(), new CityPlanner.Params(200, true, true, 0, Program.romeCore()))
                    : CityPlanner.plan(e.getValue(), mid, mid, Program.full(), CityPlanner.Params.size(radius));
            all++;
            if (p == null) { System.out.printf("%-28s no room for a forum%n", e.getKey()); continue; }
            PlanCheck c = new PlanCheck(e.getValue(), p);
            System.out.printf("%-28s %4d ms  %s%n", e.getKey(), (System.nanoTime() - t) / 1_000_000, c);
            if (c.faults.isEmpty()) sound++;
            used += c.used;
            earth += c.perLot;
            draw(p.land(e.getValue()), p, out.resolve(e.getKey() + ".png").toFile(), e.getKey() + "  " + c);
        }
        System.out.printf("sound %d/%d, used %.0f%%, earth/lot %.0f%n", sound, all, used / all * 100, earth / all);
    }

    static void draw(CityMap m, CityPlan p, File file, String title) throws IOException {
        BufferedImage img = new BufferedImage(m.w * S, m.d * S + 26, BufferedImage.TYPE_INT_RGB);
        for (int z = 0; z < m.d; z++)
            for (int x = 0; x < m.w; x++) {
                int i = z * m.w + x, y = p.target[i];
                int nx = Math.min(m.w - 1, x + 1), nz = Math.min(m.d - 1, z + 1);
                double light = 1 + 0.16 * Math.max(-3, Math.min(3, (p.target[z * m.w + nx] - y) + (p.target[nz * m.w + x] - y)));
                Color c;
                if (p.graded[i] == CityPlan.STREET) c = switch (Street.Kind.values()[p.streetKind[i]]) {
                    case MAIN -> new Color(235, 225, 200);
                    case SIDE -> new Color(205, 192, 165);
                    case WALL_LANE -> new Color(190, 178, 155);
                    case OUTSIDE -> new Color(196, 170, 120);
                };
                else if (p.graded[i] == CityPlan.WALL) c = new Color(120, 90, 80);
                else if (m.water[i]) c = new Color(70, 110, 190);
                else {
                    float k = Math.max(0, Math.min(1, (y - 60) / 80f));
                    c = new Color((int) (105 + 90 * k), (int) (150 + 30 * k), (int) (85 + 60 * k));
                    if (p.graded[i] == CityPlan.GRADED) c = new Color((c.getRed() * 3 + 230) / 4, (c.getGreen() * 3 + 160) / 4, (c.getBlue() * 3 + 60) / 4);
                }
                int rgb = shade(c, light);
                for (int b = 0; b < S; b++) for (int a = 0; a < S; a++) img.setRGB(x * S + a, z * S + b, rgb);
            }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color[] tier = {new Color(200, 70, 50), new Color(214, 120, 50), new Color(205, 165, 60), new Color(120, 150, 80), new Color(80, 130, 170), new Color(140, 95, 170)};
        for (Lot l : p.lots) {
            var r = l.rect();
            g.setColor(tier[Math.min(5, l.tier())]);
            g.fillRect(r.minX() * S, r.minZ() * S, r.sizeX() * S, r.sizeZ() * S);
            g.setColor(Color.BLACK);
            g.drawRect(r.minX() * S, r.minZ() * S, r.sizeX() * S - 1, r.sizeZ() * S - 1);
            g.setColor(Color.WHITE);
            g.fillRect(l.doorX() * S - 1, l.doorZ() * S - 1, S + 2, S + 2);
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            String t = l.wish().id().substring(l.wish().id().lastIndexOf('/') + 1);
            g.drawString(t.length() * 5 > r.sizeX() * S ? t.substring(0, Math.max(1, r.sizeX() * S / 6)) : t, r.minX() * S + 3, r.minZ() * S + 12);
            g.drawString("" + l.level(), r.minX() * S + 3, r.minZ() * S + 23);
        }
        g.setColor(new Color(150, 40, 40));
        for (WallPlan.Tower t : p.wall.towers()) { g.fillRect((t.x() - 5) * S, (t.z() - 5) * S, 11 * S, 11 * S); }
        g.setColor(new Color(230, 190, 60));
        for (WallPlan.Gate t : p.wall.gates()) g.drawRect((t.x() - 8) * S, (t.z() - 8) * S, 17 * S, 17 * S);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.PLAIN, 9));
        for (WallPlan.Tower t : p.wall.towers()) g.drawString("" + t.level(), (t.x() - 4) * S, t.z() * S + 3);
        g.setColor(Color.WHITE);
        g.fillRect(0, m.d * S, m.w * S, 26);
        g.setColor(Color.BLACK);
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.drawString(title.length() > 190 ? title.substring(0, 190) : title, 6, m.d * S + 17);
        g.dispose();
        javax.imageio.ImageIO.write(img, "png", file);
    }

    private static int shade(Color c, double k) {
        return Math.min(255, (int) (c.getRed() * k)) << 16 | Math.min(255, (int) (c.getGreen() * k)) << 8 | Math.min(255, (int) (c.getBlue() * k));
    }
}
