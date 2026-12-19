package me.mss1r.axiomata.ballistics.client.particle;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ParticleResourceContractTest {
    @Test
    void cloudSprites() throws Exception {
        for (String id : new String[]{"smoke", "smoke_burst", "muzzle_plume", "volley_smoke", "impact_dust", "ricochet_dust"}) {
            try (var stream = getClass().getResourceAsStream("/assets/axiomata/particles/" + id + ".json")) {
                assertNotNull(stream, id);
                var sprites = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonArray("textures");
                int last = switch (id) {
                    case "impact_dust", "ricochet_dust" -> ImpactCloud.SPARK;
                    case "muzzle_plume" -> 6;
                    default -> 5;
                };
                assertEquals(last + 1, sprites.size(), id);
                for (var sprite : sprites) {
                    String path = sprite.getAsString().replace("axiomata:", "/assets/axiomata/textures/particle/") + ".png";
                    assertNotNull(getClass().getResource(path), path);
                }
            }
        }
    }
}
