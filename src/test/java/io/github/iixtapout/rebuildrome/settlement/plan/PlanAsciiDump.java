package io.github.iixtapout.rebuildrome.settlement.plan;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;
import java.util.List;
class PlanAsciiDump {
    @Test void dump() {
        List<PlotSpec> L = List.of(new PlotSpec("th","townhall",1,1,33,27), new PlotSpec("tz","temple",1,1,20,26));
        List<PlotSpec> B = List.of(new PlotSpec("res","r",6,1,17,18), new PlotSpec("villa","r",2,1,14,18), new PlotSpec("rest","c",1,1,11,19), new PlotSpec("bar","m",1,2,30,30));
        int n=140; SettlementPlan p = GridPlanner.plan(HeightGrid.of(n,n,(x,z)->64), n/2,n/2,L,B,List.of(new PlotSpec("park","decor",1,1,8,11),new PlotSpec("well","decor",1,1,7,7),new PlotSpec("trees","decor",1,1,3,7)),GridPlanner.Params.DEFAULT,42);
        StringBuilder sb=new StringBuilder();
        for (int z=0;z<n;z+=2){ for(int x=0;x<n;x++){ char c='.'; if(p.isRoad(x,z))c='#'; if(p.plaza().contains(x,z))c='P';
            for (var pl:p.plots()) if(pl.footprint().contains(x,z)) c=pl.spec().role().equals("decor")?'*':(char)('a'+pl.index()%26); sb.append(c);} sb.append('\n');}
        System.out.println(sb);
    }
}
